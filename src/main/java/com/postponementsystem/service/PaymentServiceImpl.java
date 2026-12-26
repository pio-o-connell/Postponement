package com.postponementsystem.service;

import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Payment;
import com.postponementsystem.domain.PaymentAttempt;
import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.Refund;
import com.postponementsystem.domain.StripeWebhookEvent;
import com.postponementsystem.repository.PaymentDAO;
import com.postponementsystem.repository.PostponementDAO;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.checkout.Session;
import com.stripe.model.Charge;

@Service
@Transactional(readOnly = true)
public class PaymentServiceImpl implements PaymentService {
	@Autowired
	private PaymentDAO paymentDAO;
	@Autowired
	private PostponementDAO postponementDAO;
	@Autowired
	private StripeGateway stripeGateway;

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Payment createObligation(String applicationType, long applicationId, String studentId) {
		String type = normalizeType(applicationType);
		long amountMinor = "MODULE".equals(type) ? 5000 : 10000;
		Payment payment = paymentDAO.findByApplication(type, applicationId);
		if (payment != null) return payment;
		return paymentDAO.createObligation(type, applicationId, studentId, amountMinor);
	}

	@Override
	public Payment getObligation(String applicationType, long applicationId) {
		return paymentDAO.findByApplication(normalizeType(applicationType), applicationId);
	}

	@Override
	public Payment getForStudent(long paymentId, String studentId) {
		Payment payment = paymentDAO.findById(paymentId);
		if (payment == null || !payment.getStudentId().equals(studentId)) {
			throw new AccessDeniedException("You may only access your own payment.");
		}
		return payment;
	}

	@Override
	public boolean hasSucceeded(String applicationType, long applicationId) {
		return paymentDAO.hasSucceeded(normalizeType(applicationType), applicationId);
	}

	@Override
	public String createCheckoutSession(String applicationType, long applicationId, String studentId,
			String successUrl, String cancellationUrl) {
		String type = normalizeType(applicationType);
		Payment payment = paymentDAO.findByApplication(type, applicationId);
		if (payment == null) throw new IllegalArgumentException("Payment obligation does not exist.");
		if (!payment.getStudentId().equals(studentId)) {
			throw new AccessDeniedException("You may only pay for your own application.");
		}
		if (payment.isSucceeded()) throw new IllegalStateException("Payment has already succeeded.");
		PaymentAttempt existing = paymentDAO.findLatestPendingAttempt(payment.getPaymentId());
		if (existing != null && existing.getStripeSessionId() != null && !existing.getStripeSessionId().isBlank()) {
			return "https://checkout.stripe.com/c/pay/" + existing.getStripeSessionId();
		}
		StripeGateway.CheckoutSessionResult result =
				stripeGateway.createCheckoutSession(payment, successUrl, cancellationUrl);
		String idempotencyKey = "checkout-" + payment.getPaymentId() + "-" + System.nanoTime();
		paymentDAO.createAttempt(payment, result.sessionId(), idempotencyKey);
		return result.checkoutUrl() == null
				? "https://checkout.stripe.com/c/pay/" + result.sessionId()
				: result.checkoutUrl();
	}

	@Override
	public List<PaymentAttempt> listAttempts(long paymentId, String studentId) {
		getForStudent(paymentId, studentId);
		return paymentDAO.listAttempts(paymentId);
	}

	@Override
	public List<Payment> listAll() {
		return paymentDAO.listPayments();
	}

	@Override
	public List<Payment> search(String studentId, String applicationReference, String applicationType,
			String paymentStatus, String refundStatus, Date from, Date to) {
		return paymentDAO.searchPayments(studentId, applicationReference, applicationType,
				paymentStatus, refundStatus, from, to);
	}

	@Override
	public Payment getPayment(long paymentId) {
		return paymentDAO.findById(paymentId);
	}

	@Override
	public List<Refund> listRefunds(long paymentId) {
		return paymentDAO.listRefunds(paymentId);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Refund initiateRefund(long paymentId, long amountMinor, String reason, long initiatedBy) {
		Payment payment = paymentDAO.findById(paymentId);
		if (payment == null) throw new IllegalArgumentException("Payment does not exist.");
		Refund refund = paymentDAO.createRefund(payment, amountMinor, reason, initiatedBy,
				"refund-" + paymentId + "-" + System.nanoTime());
		try {
			String stripeRefundId = stripeGateway.createRefund(payment, amountMinor, reason);
			paymentDAO.markRefundSubmitted(refund, stripeRefundId);
			return refund;
		} catch (RuntimeException e) {
			paymentDAO.markRefundStatus(refund, Refund.FAILED);
			throw e;
		}
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void processVerifiedWebhook(Event event) {
		if (event == null || event.getId() == null || event.getId().isBlank() || event.getType() == null) {
			throw new IllegalArgumentException("Invalid Stripe event.");
		}
		StripeWebhookEvent webhook = paymentDAO.createOrGetWebhookEvent(event.getId(), event.getType());
		if (StripeWebhookEvent.PROCESSED.equals(webhook.getProcessingStatus())) {
			return;
		}
		try {
			switch (event.getType()) {
				case "checkout.session.completed":
				case "checkout.session.async_payment_succeeded":
					processCheckoutSuccess(event);
					break;
				case "checkout.session.async_payment_failed":
					processCheckoutFailure(event, "FAILED");
					break;
				case "checkout.session.expired":
					processCheckoutFailure(event, "EXPIRED");
					break;
				case "charge.refunded":
				case "refund.created":
				case "refund.updated":
					processRefundEvent(event);
					break;
				default:
					break;
			}
			paymentDAO.markWebhookProcessed(webhook);
		} catch (RuntimeException e) {
			paymentDAO.markWebhookFailed(webhook, e.getMessage());
			throw e;
		}
	}

	private void processCheckoutSuccess(Event event) {
		EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
		Object data = deserializer.getObject().orElse(null);
		if (!(data instanceof Session session)) {
			throw new IllegalArgumentException("Stripe Checkout session data is missing.");
		}
		String paymentStatus = session.getPaymentStatus();
		if (!"paid".equalsIgnoreCase(paymentStatus)) {
			return;
		}
		if (!"eur".equalsIgnoreCase(session.getCurrency())) {
			throw new IllegalArgumentException("Stripe Checkout currency is not EUR.");
		}
		Payment payment = paymentDAO.findByAttemptSessionId(session.getId());
		if (payment == null) {
			throw new IllegalArgumentException("Stripe Checkout session is not associated with a payment.");
		}
		if (session.getAmountTotal() == null || session.getAmountTotal().longValue() != payment.getAmountMinor()) {
			throw new IllegalArgumentException("Stripe Checkout amount does not match the payment obligation.");
		}
		PaymentAttempt attempt = paymentDAO.findAttemptBySessionId(session.getId());
		String paymentIntentId = session.getPaymentIntent() == null ? null : session.getPaymentIntent();
		paymentDAO.markAttemptPaid(attempt, payment, paymentIntentId);
		postponementDAO.markPaymentEligible(payment.getApplicationType(), payment.getApplicationId());
	}

	private void processCheckoutFailure(Event event, String status) {
		EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
		Object data = deserializer.getObject().orElse(null);
		if (!(data instanceof Session session)) return;
		PaymentAttempt attempt = paymentDAO.findAttemptBySessionId(session.getId());
		if (attempt == null) return;
		Payment payment = paymentDAO.findById(attempt.getPaymentId());
		paymentDAO.markAttemptFailed(attempt, payment, status);
	}

	private void processRefundEvent(Event event) {
		EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
		Object data = deserializer.getObject().orElse(null);
		String refundId;
		String status = null;
		if (data instanceof com.stripe.model.Refund refund) {
			refundId = refund.getId();
			status = refund.getStatus();
		} else if (data instanceof Charge charge) {
			refundId = charge.getId();
			status = "SUCCEEDED";
		} else {
			return;
		}
		List<Refund> refunds = listRefundsByStripeId(refundId);
		for (Refund refund : refunds) {
			if ("succeeded".equalsIgnoreCase(status)) paymentDAO.markRefundStatus(refund, Refund.SUCCEEDED);
			else if ("failed".equalsIgnoreCase(status)) paymentDAO.markRefundStatus(refund, Refund.FAILED);
			else if ("canceled".equalsIgnoreCase(status) || "cancelled".equalsIgnoreCase(status))
				paymentDAO.markRefundStatus(refund, Refund.CANCELLED);
			else paymentDAO.markRefundStatus(refund, Refund.PROCESSING);
		}
	}

	private List<Refund> listRefundsByStripeId(String stripeRefundId) {
		if (stripeRefundId == null) return List.of();
		// Stripe charge/refund events identify refunds through the refund ID or charge ID.
		// The payment register still correlates the Refund row through its persisted Stripe reference.
		List<Payment> payments = paymentDAO.listPayments();
		for (Payment payment : payments) {
			for (Refund refund : paymentDAO.listRefunds(payment.getPaymentId())) {
				if (stripeRefundId.equals(refund.getStripeRefundId())) return List.of(refund);
			}
		}
		return List.of();
	}

	@Override
	public void markCheckoutFailed(String sessionId, String status) {
		PaymentAttempt attempt = paymentDAO.findAttemptBySessionId(sessionId);
		if (attempt == null) return;
		Payment payment = paymentDAO.findById(attempt.getPaymentId());
		paymentDAO.markAttemptFailed(attempt, payment, status);
	}

	@Override
	public long sumSuccessfulPayments() { return paymentDAO.sumSuccessfulPayments(); }

	@Override
	public long sumRefunds() { return paymentDAO.sumRefunds(); }

	@Override
	public long countOutstanding() { return paymentDAO.countByStatus(Payment.PENDING) + paymentDAO.countByStatus(Payment.PROCESSING); }

	@Override
	public long countFailed() { return paymentDAO.countByStatus(Payment.FAILED) + paymentDAO.countByStatus(Payment.EXPIRED) + paymentDAO.countByStatus(Payment.CANCELLED); }

	@Override
	public long countAwaitingConfirmation() { return paymentDAO.countByStatus(Payment.PROCESSING); }

	@Override
	public Postponement getApplicationForStudent(String applicationType, long applicationId, String studentId) {
		if ("MODULE".equals(normalizeType(applicationType))) {
			Postponement postponement = postponementDAO.getPostponementDetail((int) applicationId);
			if (postponement == null || !studentId.equals(postponement.getStudentId())) {
				throw new AccessDeniedException("You may only access your own application.");
			}
			return postponement;
		}
		throw new IllegalArgumentException("Programme payment details must be viewed by programme application.");
	}

	private String normalizeType(String applicationType) {
		if (applicationType == null) throw new IllegalArgumentException("Application type is required.");
		String normalized = applicationType.trim().toUpperCase(Locale.ROOT);
		if (!"MODULE".equals(normalized) && !"PROGRAMME".equals(normalized)) {
			throw new IllegalArgumentException("Unknown application type.");
		}
		return normalized;
	}
}
