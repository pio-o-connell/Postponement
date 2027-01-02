package com.postponementsystem.service;

import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import com.postponementsystem.domain.Payment;
import com.postponementsystem.domain.PaymentAttempt;
import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.Refund;
import com.postponementsystem.domain.StripeWebhookEvent;
import com.postponementsystem.domain.UserAccount;
import com.postponementsystem.repository.PaymentDAO;
import com.postponementsystem.repository.PostponementDAO;
import com.postponementsystem.repository.UserAccountDAO;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.checkout.Session;

@Service
@Transactional(readOnly = true)
public class PaymentServiceImpl implements PaymentService {
	private static final Logger logger = LoggerFactory.getLogger(PaymentServiceImpl.class);
	@Autowired
	private PaymentDAO paymentDAO;
	@Autowired
	private PostponementDAO postponementDAO;
	@Autowired
	private StripeGateway stripeGateway;
	@Autowired
	private UserAccountDAO userAccountDAO;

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
		if (payment == null || !paymentDAO.sameStudent(payment.getStudentId(), studentId)) {
			throw new AccessDeniedException("You may only access your own payment.");
		}
		return payment;
	}

	@Override
	public List<Payment> listForStudent(String studentId) {
		if (studentId == null || studentId.isBlank()) {
			throw new AccessDeniedException("An authenticated student account is required.");
		}
		return paymentDAO.listForStudent(studentId);
	}

	@Override
	public boolean hasSucceeded(String applicationType, long applicationId) {
		return paymentDAO.hasSucceeded(normalizeType(applicationType), applicationId);
	}

	@Override
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public String createCheckoutSession(String applicationType, long applicationId, String studentId,
			String successUrl, String cancellationUrl) {
		String type = normalizeType(applicationType);
		Payment payment = paymentDAO.findByApplication(type, applicationId);
		if (payment == null) {
			if (!postponementDAO.isPayableApplication(type, applicationId, studentId)) {
				throw new IllegalArgumentException("Payment obligation does not exist.");
			}
			long amountMinor = "MODULE".equals(type) ? 5000 : 10000;
			payment = paymentDAO.createObligation(type, applicationId, studentId, amountMinor);
		}
		if (!paymentDAO.sameStudent(payment.getStudentId(), studentId)) {
			throw new AccessDeniedException("You may only pay for your own application.");
		}
		if (payment.isSucceeded()) throw new IllegalStateException("Payment has already succeeded.");
		if (!postponementDAO.isPayableApplication(type, applicationId, payment.getStudentId())) {
			throw new IllegalStateException("This application is no longer available for payment.");
		}
		PaymentAttempt attempt = paymentDAO.reserveAttempt(payment.getPaymentId());
		if (attempt.getStripeSessionId() != null) {
			Session existing = stripeGateway.retrieveSession(attempt.getStripeSessionId());
			if ("expired".equals(existing.getStatus()) && "unpaid".equals(existing.getPaymentStatus())) {
				validateCheckoutSession(existing, payment);
				paymentDAO.markAttemptFailed(attempt, payment, "EXPIRED");
				attempt = paymentDAO.reserveAttempt(payment.getPaymentId());
				if (attempt.getStripeSessionId() != null) {
					return stripeGateway.retrieveCheckoutSession(attempt.getStripeSessionId()).checkoutUrl();
				}
			} else if ("paid".equalsIgnoreCase(existing.getPaymentStatus())) {
				if (!confirmCheckoutSession(existing, payment)) {
					throw new IllegalStateException("Checkout is not complete; payment confirmation is pending.");
				}
				return successUrl.replace("{CHECKOUT_SESSION_ID}", existing.getId());
			} else {
				if (!"open".equals(existing.getStatus()) || existing.getUrl() == null || existing.getUrl().isBlank()) {
					throw new IllegalStateException("Checkout is no longer open; payment confirmation may still be pending.");
				}
				return existing.getUrl();
			}
		}
		if (attempt.getCreatedAt().getTime() < System.currentTimeMillis() - 20L * 60 * 60 * 1000) {
			throw new IllegalStateException("The earlier checkout requires administrator reconciliation before retrying.");
		}
		StripeGateway.CheckoutSessionResult result = stripeGateway.createCheckoutSession(payment, successUrl,
				cancellationUrl, attempt.getIdempotencyKey());
		paymentDAO.attachSession(attempt.getAttemptId(), result.sessionId());
		return result.checkoutUrl();
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public boolean confirmCheckoutReturn(String applicationType, long applicationId, String studentId, String sessionId) {
		Payment payment = paymentDAO.findByApplication(normalizeType(applicationType), applicationId);
		if (payment == null || !paymentDAO.sameStudent(payment.getStudentId(), studentId)) {
			throw new AccessDeniedException("You may only access your own payment.");
		}
		if (sessionId == null || sessionId.isBlank()) {
			throw new IllegalArgumentException("Stripe Checkout session ID is required.");
		}
		PaymentAttempt attempt = paymentDAO.findAttemptBySessionId(sessionId);
		if (attempt == null || attempt.getPaymentId() != payment.getPaymentId()) {
			throw new IllegalArgumentException("Stripe Checkout session does not match the payment.");
		}
		Session session = stripeGateway.retrieveSession(sessionId);
		if (session == null || !sessionId.equals(session.getId())) {
			throw new IllegalArgumentException("Stripe Checkout session does not match the requested session.");
		}
		return confirmCheckoutSession(session, payment);
	}

	@Override
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public boolean reconcileCheckout(long paymentId, long attemptId) {
		requirePaymentAdministrator();
		Payment payment = paymentDAO.findById(paymentId);
		if (payment == null) throw new IllegalArgumentException("Payment does not exist.");
		PaymentAttempt attempt = paymentDAO.listAttempts(paymentId).stream()
				.filter(candidate -> candidate.getAttemptId() == attemptId).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Attempt does not belong to this payment."));
		String sessionId = attempt.getStripeSessionId();
		if (sessionId == null || sessionId.isBlank()) {
			throw new IllegalStateException("The Checkout session ID was not recorded; reconcile with Stripe manually.");
		}
		Session session = stripeGateway.retrieveSession(sessionId);
		if (session == null || !sessionId.equals(session.getId())) {
			throw new IllegalArgumentException("Stripe Checkout session does not match the recorded session.");
		}
		return confirmCheckoutSession(session, payment);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void resolveLecturerNotification(long paymentId, String resolution, boolean checkedDelivery) {
		UserAccount administrator = requirePaymentAdministrator();
		if (!checkedDelivery) {
			throw new IllegalArgumentException("Confirm that the worker has stopped and delivery was checked.");
		}
		if (!Payment.NOTIFICATION_SENT.equals(resolution) && !Payment.NOTIFICATION_FAILED.equals(resolution)) {
			throw new IllegalArgumentException("Choose whether the notification was sent or needs manual follow-up.");
		}
		paymentDAO.finishLecturerNotification(paymentId, resolution);
		logger.info("Administrator {} resolved lecturer notification for payment {} as {}",
				administrator.getUsername(), paymentId, resolution);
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
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public Refund initiateRefund(long paymentId, long amountMinor, String reason) {
		UserAccount administrator = requirePaymentAdministrator();
		Payment payment = paymentDAO.findById(paymentId);
		if (payment == null) throw new IllegalArgumentException("Payment does not exist.");
		Refund refund = paymentDAO.createRefund(payment, amountMinor, reason, administrator.getUserId());
		String stripeRefundId = stripeGateway.createRefund(payment, amountMinor, reason, refund.getRefundId());
		paymentDAO.markRefundSubmitted(refund, stripeRefundId);
		return paymentDAO.findRefundById(refund.getRefundId());
	}

	private UserAccount requirePaymentAdministrator() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| authentication.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
			throw new AccessDeniedException("Administrator access is required to manage payments.");
		}
		UserAccount administrator = userAccountDAO.findByUsername(authentication.getName());
		if (administrator == null || !administrator.isEnabled() || !administrator.hasRole("ROLE_ADMIN")) {
			throw new AccessDeniedException("An enabled administrator account is required to manage payments.");
		}
		return administrator;
	}

	@Override
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public Refund reconcileRefund(long paymentId, long refundId, String stripeRefundId) {
		requirePaymentAdministrator();
		Refund refund = paymentDAO.findRefundById(refundId);
		if (refund == null || refund.getPaymentId() != paymentId) {
			throw new IllegalArgumentException("Refund does not belong to this payment.");
		}
		String supplied = stripeRefundId == null ? "" : stripeRefundId.trim();
		String stored = refund.getStripeRefundId();
		if (stored != null && !supplied.isEmpty() && !stored.equals(supplied)) {
			throw new IllegalArgumentException("The supplied Stripe refund ID differs from the recorded ID.");
		}
		String reference = stored == null ? supplied : stored;
		if (reference.isBlank()) {
			throw new IllegalArgumentException("Find the Stripe refund ID before reconciling this uncertain refund.");
		}
		Payment payment = paymentDAO.findById(paymentId);
		com.stripe.model.Refund stripeRefund = stripeGateway.retrieveRefund(reference);
		if (payment == null || !payment.isSucceeded() || payment.getStripePaymentIntentId() == null
				|| payment.getStripePaymentIntentId().isBlank() || stripeRefund == null
				|| !reference.equals(stripeRefund.getId())
				|| !payment.getStripePaymentIntentId().equals(stripeRefund.getPaymentIntent())
				|| stripeRefund.getAmount() == null || stripeRefund.getAmount().longValue() != refund.getAmountMinor()
				|| !refund.getCurrency().equalsIgnoreCase(stripeRefund.getCurrency())
				|| stripeRefund.getMetadata() == null
				|| !Long.toString(refundId).equals(stripeRefund.getMetadata().get("local_refund_id"))) {
			throw new IllegalStateException("Stripe refund does not match the recorded refund and payment.");
		}
		String status = stripeRefund.getStatus();
		String localStatus;
		if ("succeeded".equalsIgnoreCase(status)) localStatus = Refund.SUCCEEDED;
		else if ("failed".equalsIgnoreCase(status)) localStatus = Refund.FAILED;
		else if ("canceled".equalsIgnoreCase(status)) localStatus = Refund.CANCELLED;
		else if ("pending".equalsIgnoreCase(status) || "requires_action".equalsIgnoreCase(status))
			localStatus = Refund.PROCESSING;
		else throw new IllegalStateException("Unrecognized Stripe refund status.");
		return paymentDAO.recordVerifiedRefund(refundId, reference, localStatus);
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
		if (!"paid".equalsIgnoreCase(session.getPaymentStatus())) return;
		Payment payment = paymentDAO.findByAttemptSessionId(session.getId());
		if (payment == null) {
			throw new IllegalArgumentException("Stripe Checkout session is not associated with a payment.");
		}
		confirmCheckoutSession(session, payment);
	}

	private void validateCheckoutSession(Session session, Payment payment) {
		PaymentAttempt attempt = paymentDAO.findAttemptBySessionId(session.getId());
		if (attempt == null || attempt.getPaymentId() != payment.getPaymentId()) {
			throw new IllegalArgumentException("Stripe Checkout session does not match the payment attempt.");
		}
		if (!"eur".equalsIgnoreCase(session.getCurrency())) {
			throw new IllegalArgumentException("Stripe Checkout currency is not EUR.");
		}
		long expectedAmount = "MODULE".equals(payment.getApplicationType()) ? 5000
				: "PROGRAMME".equals(payment.getApplicationType()) ? 10000 : -1;
		if (!Payment.EUR.equalsIgnoreCase(payment.getCurrency()) || payment.getAmountMinor() != expectedAmount
				|| session.getAmountTotal() == null || session.getAmountTotal().longValue() != expectedAmount) {
			throw new IllegalArgumentException("Stripe Checkout amount does not match the payment obligation.");
		}
		if (session.getMetadata() == null
				|| !Long.toString(payment.getPaymentId()).equals(session.getMetadata().get("payment_id"))
				|| !Long.toString(payment.getApplicationId()).equals(session.getMetadata().get("application_id"))
				|| !payment.getApplicationType().equals(session.getMetadata().get("application_type"))
				|| !payment.getStudentId().equals(session.getMetadata().get("student_id"))) {
			throw new IllegalArgumentException("Stripe Checkout metadata does not match the payment obligation.");
		}
		if (!postponementDAO.applicationBelongsToStudent(payment.getApplicationType(),
				payment.getApplicationId(), payment.getStudentId())) {
			throw new IllegalArgumentException("Payment is not associated with the student's application.");
		}
	}

	private boolean confirmCheckoutSession(Session session, Payment payment) {
		validateCheckoutSession(session, payment);
		if (!"complete".equalsIgnoreCase(session.getStatus())
				|| !"paid".equalsIgnoreCase(session.getPaymentStatus())) return false;
		PaymentAttempt attempt = paymentDAO.findAttemptBySessionId(session.getId());
		String paymentIntentId = session.getPaymentIntent() == null ? null : session.getPaymentIntent();
		if (paymentIntentId == null || paymentIntentId.isBlank()) {
			throw new IllegalArgumentException("Stripe Checkout payment intent is missing.");
		}
		paymentDAO.markAttemptPaid(attempt, payment, paymentIntentId);
		return true;
	}

	private void processCheckoutFailure(Event event, String status) {
		EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
		Object data = deserializer.getObject().orElse(null);
		if (!(data instanceof Session session)) throw new IllegalArgumentException("Stripe Checkout session data is missing.");
		PaymentAttempt attempt = paymentDAO.findAttemptBySessionId(session.getId());
		if (attempt == null) throw new IllegalStateException("Stripe Checkout session is not associated with a payment.");
		Payment payment = paymentDAO.findById(attempt.getPaymentId());
		paymentDAO.markAttemptFailed(attempt, payment, status);
	}

	private void processRefundEvent(Event event) {
		EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
		Object data = deserializer.getObject().orElse(null);
		if ("charge.refunded".equals(event.getType())) return;
		if (!(data instanceof com.stripe.model.Refund stripeRefund) || stripeRefund.getId() == null) {
			throw new IllegalArgumentException("Stripe refund data is missing.");
		}
		Refund refund = paymentDAO.findRefundByStripeId(stripeRefund.getId());
		if (refund == null && stripeRefund.getMetadata() != null
				&& stripeRefund.getMetadata().get("local_refund_id") != null) {
			refund = paymentDAO.findRefundById(Long.parseLong(stripeRefund.getMetadata().get("local_refund_id")));
		}
		if (refund == null) throw new IllegalStateException("Stripe refund is not associated with a local refund.");
		Payment payment = paymentDAO.findById(refund.getPaymentId());
		if (payment == null || !java.util.Objects.equals(payment.getStripePaymentIntentId(), stripeRefund.getPaymentIntent())
				|| stripeRefund.getAmount() == null || refund.getAmountMinor() != stripeRefund.getAmount()
				|| !"eur".equalsIgnoreCase(stripeRefund.getCurrency())) {
			throw new IllegalStateException("Stripe refund does not match the local refund.");
		}
		paymentDAO.markRefundSubmitted(refund, stripeRefund.getId());
		String status = stripeRefund.getStatus();
		if ("succeeded".equalsIgnoreCase(status)) paymentDAO.markRefundStatus(refund, Refund.SUCCEEDED);
		else if ("failed".equalsIgnoreCase(status)) paymentDAO.markRefundStatus(refund, Refund.FAILED);
		else if ("canceled".equalsIgnoreCase(status)) paymentDAO.markRefundStatus(refund, Refund.CANCELLED);
		else if ("pending".equalsIgnoreCase(status) || "requires_action".equalsIgnoreCase(status))
			paymentDAO.markRefundStatus(refund, Refund.PROCESSING);
		else throw new IllegalStateException("Unrecognized Stripe refund status.");
	}

	@Override
	@Transactional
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
			if (postponement == null || !paymentDAO.sameStudent(postponement.getStudentId(), studentId)) {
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
