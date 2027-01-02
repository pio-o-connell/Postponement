package com.postponementsystem.repository;

import java.util.Date;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import com.postponementsystem.domain.Payment;
import com.postponementsystem.domain.PaymentAttempt;
import com.postponementsystem.domain.Refund;
import com.postponementsystem.domain.StripeWebhookEvent;

@Repository
@Transactional(readOnly = true)
public class PaymentJpaRepository extends AbstractJpaRepository implements PaymentDAO {

	@Override
	@Transactional
	public Payment createObligation(String applicationType, long applicationId, String studentId, long amountMinor) {
		Payment existing = findByApplication(applicationType, applicationId);
		if (existing != null) {
			return existing;
		}
		if (!((applicationType.equals("MODULE") && amountMinor == 5000)
				|| (applicationType.equals("PROGRAMME") && amountMinor == 10000))) {
			throw new IllegalArgumentException("Invalid application fee.");
		}
		Date now = new Date();
		Payment payment = new Payment();
		payment.setApplicationType(applicationType);
		payment.setApplicationId(applicationId);
		payment.setStudentId(studentId);
		payment.setAmountMinor(amountMinor);
		payment.setCurrency(Payment.EUR);
		payment.setPaymentStatus(Payment.PENDING);
		payment.setCreatedAt(now);
		payment.setUpdatedAt(now);
		em.persist(payment);
		em.flush();
		return payment;
	}

	@Override
	public Payment findByApplication(String applicationType, long applicationId) {
		List<Payment> found = em.createQuery("select p from Payment p "
				+ "where p.applicationType = :type and p.applicationId = :id", Payment.class)
				.setParameter("type", applicationType).setParameter("id", applicationId).getResultList();
		return found.isEmpty() ? null : found.get(0);
	}

	@Override
	public Payment findById(long paymentId) {
		return em.find(Payment.class, paymentId);
	}

	@Override
	public boolean sameStudent(String firstStudentId, String secondStudentId) {
		if (firstStudentId == null || secondStudentId == null) return false;
		return count(em.createQuery("select count(s) from Student s where s.studentId = :first "
				+ "and s.studentId = :second", Long.class)
				.setParameter("first", firstStudentId).setParameter("second", secondStudentId)) > 0;
	}

	@Override
	public List<Payment> listForStudent(String studentId) {
		return em.createQuery("select p from Payment p, Student s where s.studentId = :student "
				+ "and s.studentId = p.studentId order by p.createdAt desc", Payment.class)
				.setParameter("student", studentId).getResultList();
	}

	@Override
	public Payment findByAttemptSessionId(String sessionId) {
		List<PaymentAttempt> attempts = em.createQuery("select a from PaymentAttempt a "
				+ "where a.stripeSessionId = :session", PaymentAttempt.class)
				.setParameter("session", sessionId).getResultList();
		if (attempts.isEmpty()) return null;
		return em.find(Payment.class, attempts.get(0).getPaymentId());
	}

	@Override
	public boolean hasSucceeded(String applicationType, long applicationId) {
		return count(em.createQuery("select count(p) from Payment p "
				+ "where p.applicationType = :type and p.applicationId = :id "
				+ "and p.paymentStatus = 'SUCCEEDED'", Long.class)
				.setParameter("type", applicationType).setParameter("id", applicationId)) > 0;
	}

	@Override
	@Transactional
	public PaymentAttempt reserveAttempt(long paymentId) {
		Payment locked = em.find(Payment.class, paymentId, LockModeType.PESSIMISTIC_WRITE);
		if (locked == null) throw new IllegalArgumentException("Payment does not exist.");
		if (locked.isSucceeded()) throw new IllegalStateException("Payment has already succeeded.");
		if (Payment.EUR.equals(locked.getCurrency()) == false) throw new IllegalStateException("Invalid payment currency.");
		PaymentAttempt existing = findLatestPendingAttempt(paymentId);
		if (existing != null) return existing;
		Date now = new Date();
		PaymentAttempt attempt = new PaymentAttempt();
		attempt.setPaymentId(locked.getPaymentId());
		attempt.setAttemptStatus(PaymentAttempt.PENDING);
		attempt.setIdempotencyKey("checkout-" + UUID.randomUUID());
		attempt.setCreatedAt(now);
		attempt.setUpdatedAt(now);
		em.persist(attempt);
		locked.setPaymentStatus(Payment.PROCESSING);
		locked.setUpdatedAt(now);
		em.flush();
		return attempt;
	}

	@Override
	@Transactional
	public void attachSession(long attemptId, String sessionId) {
		if (sessionId == null || sessionId.isBlank()) throw new IllegalArgumentException("Stripe session ID is required.");
		PaymentAttempt attempt = em.find(PaymentAttempt.class, attemptId, LockModeType.PESSIMISTIC_WRITE);
		if (attempt == null) throw new IllegalArgumentException("Payment attempt does not exist.");
		if (attempt.getStripeSessionId() != null && !sessionId.equals(attempt.getStripeSessionId())) {
			throw new IllegalStateException("Payment attempt already has a different Stripe session.");
		}
		attempt.setStripeSessionId(sessionId);
		attempt.setUpdatedAt(new Date());
	}

	@Override
	public PaymentAttempt findAttemptBySessionId(String sessionId) {
		List<PaymentAttempt> found = em.createQuery("select a from PaymentAttempt a "
				+ "where a.stripeSessionId = :session", PaymentAttempt.class)
				.setParameter("session", sessionId).getResultList();
		return found.isEmpty() ? null : found.get(0);
	}

	@Override
	public PaymentAttempt findLatestPendingAttempt(long paymentId) {
		List<PaymentAttempt> found = em.createQuery("select a from PaymentAttempt a "
				+ "where a.paymentId = :id and a.attemptStatus = 'PENDING' order by a.createdAt desc",
				PaymentAttempt.class).setParameter("id", paymentId).setMaxResults(1).getResultList();
		return found.isEmpty() ? null : found.get(0);
	}

	@Override
	@Transactional
	public void markAttemptPaid(PaymentAttempt attempt, Payment payment, String paymentIntentId) {
		PaymentAttempt lockedAttempt = em.find(PaymentAttempt.class, attempt.getAttemptId(), LockModeType.PESSIMISTIC_WRITE);
		Payment lockedPayment = em.find(Payment.class, payment.getPaymentId(), LockModeType.PESSIMISTIC_WRITE);
		if (lockedAttempt == null || lockedPayment == null) throw new IllegalStateException("Payment or attempt no longer exists.");
		em.refresh(lockedAttempt, LockModeType.PESSIMISTIC_WRITE);
		em.refresh(lockedPayment, LockModeType.PESSIMISTIC_WRITE);
		if (lockedAttempt.getPaymentId() != lockedPayment.getPaymentId()) {
			throw new IllegalStateException("Payment attempt does not match the payment.");
		}
		if (lockedPayment.isSucceeded()) {
			if (!java.util.Objects.equals(lockedPayment.getStripePaymentIntentId(), paymentIntentId)) {
				throw new IllegalStateException("A different payment has already succeeded for this obligation.");
			}
			return;
		}
		lockedAttempt.setAttemptStatus(PaymentAttempt.PAID);
		lockedAttempt.setStripePaymentIntentId(paymentIntentId);
		lockedAttempt.setUpdatedAt(new Date());
		lockedPayment.setPaymentStatus(Payment.SUCCEEDED);
		lockedPayment.setStripePaymentIntentId(paymentIntentId);
		lockedPayment.setPaidAt(new Date());
		lockedPayment.setUpdatedAt(new Date());
	}

	@Override
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public boolean claimLecturerNotification(long paymentId) {
		return em.createQuery("update Payment p set p.lecturerNotificationStatus = :claimed "
				+ "where p.paymentId = :id and p.paymentStatus = :paid and p.lecturerNotificationStatus = :pending")
				.setParameter("claimed", Payment.NOTIFICATION_CLAIMED)
				.setParameter("id", paymentId)
				.setParameter("paid", Payment.SUCCEEDED)
				.setParameter("pending", Payment.NOTIFICATION_PENDING)
				.executeUpdate() == 1;
	}

	@Override
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void finishLecturerNotification(long paymentId, String status) {
		if (!Payment.NOTIFICATION_SENT.equals(status) && !Payment.NOTIFICATION_FAILED.equals(status)) {
			throw new IllegalArgumentException("Invalid lecturer notification status.");
		}
		int updated = em.createQuery("update Payment p set p.lecturerNotificationStatus = :status "
				+ "where p.paymentId = :id and p.lecturerNotificationStatus = :claimed")
				.setParameter("status", status).setParameter("id", paymentId)
				.setParameter("claimed", Payment.NOTIFICATION_CLAIMED).executeUpdate();
		if (updated != 1) throw new IllegalStateException("Lecturer notification claim no longer exists.");
	}

	@Override
	@Transactional
	public void markAttemptFailed(PaymentAttempt attempt, Payment payment, String status) {
		PaymentAttempt lockedAttempt = em.find(PaymentAttempt.class, attempt.getAttemptId(), LockModeType.PESSIMISTIC_WRITE);
		Payment lockedPayment = em.find(Payment.class, payment.getPaymentId(), LockModeType.PESSIMISTIC_WRITE);
		if (lockedAttempt == null || lockedPayment == null) throw new IllegalStateException("Payment or attempt no longer exists.");
		em.refresh(lockedAttempt, LockModeType.PESSIMISTIC_WRITE);
		em.refresh(lockedPayment, LockModeType.PESSIMISTIC_WRITE);
		if (lockedAttempt.getPaymentId() != lockedPayment.getPaymentId()) {
			throw new IllegalStateException("Payment attempt does not match the payment.");
		}
		if (PaymentAttempt.PAID.equals(lockedAttempt.getAttemptStatus())) return;
		String normalized = "EXPIRED".equalsIgnoreCase(status) ? PaymentAttempt.EXPIRED
				: "CANCELLED".equalsIgnoreCase(status) ? PaymentAttempt.CANCELLED : PaymentAttempt.FAILED;
		lockedAttempt.setAttemptStatus(normalized);
		lockedAttempt.setUpdatedAt(new Date());
		if (!lockedPayment.isSucceeded()) {
			PaymentAttempt pending = findLatestPendingAttempt(lockedPayment.getPaymentId());
			lockedPayment.setPaymentStatus(pending != null ? Payment.PROCESSING
					: normalized.equals(PaymentAttempt.EXPIRED) ? Payment.EXPIRED
					: normalized.equals(PaymentAttempt.CANCELLED) ? Payment.CANCELLED : Payment.FAILED);
			lockedPayment.setUpdatedAt(new Date());
		}
	}

	@Override
	@Transactional
	public void markPaymentSucceeded(Payment payment, String paymentIntentId) {
		Payment locked = em.find(Payment.class, payment.getPaymentId(), LockModeType.PESSIMISTIC_WRITE);
		if (locked == null || locked.isSucceeded()) return;
		Date now = new Date();
		locked.setPaymentStatus(Payment.SUCCEEDED);
		locked.setStripePaymentIntentId(paymentIntentId);
		locked.setPaidAt(now);
		locked.setUpdatedAt(now);
	}

	@Override
	public List<PaymentAttempt> listAttempts(long paymentId) {
		return em.createQuery("select a from PaymentAttempt a where a.paymentId = :id order by a.createdAt desc",
				PaymentAttempt.class).setParameter("id", paymentId).getResultList();
	}

	@Override
	public List<Payment> listPayments() {
		return em.createQuery("select p from Payment p order by p.createdAt desc", Payment.class).getResultList();
	}

	@Override
	public List<Payment> searchPayments(String studentId, String applicationReference, String applicationType,
			String paymentStatus, String refundStatus, Date from, Date to) {
		StringBuilder jpql = new StringBuilder("select p from Payment p where 1=1");
		if (studentId != null && !studentId.isBlank()) jpql.append(" and lower(p.studentId) like :student");
		if (applicationReference != null && !applicationReference.isBlank()) {
			try {
				Long.parseLong(applicationReference.trim());
				jpql.append(" and p.applicationId = :applicationId");
			} catch (NumberFormatException e) {
				jpql.append(" and p.applicationType = :applicationReferenceType");
			}
		}
		if (applicationType != null && !applicationType.isBlank()) jpql.append(" and p.applicationType = :type");
		if (paymentStatus != null && !paymentStatus.isBlank()) jpql.append(" and p.paymentStatus = :status");
		if (from != null) jpql.append(" and p.paidAt >= :from");
		if (to != null) jpql.append(" and p.paidAt <= :to");
		if (refundStatus != null && !refundStatus.isBlank()) {
			jpql.append(" and exists (select r from Refund r where r.paymentId = p.paymentId and r.refundStatus = :refundStatus)");
		}
		jpql.append(" order by p.createdAt desc");
		TypedQuery<Payment> query = em.createQuery(jpql.toString(), Payment.class);
		if (studentId != null && !studentId.isBlank()) query.setParameter("student", "%" + studentId.toLowerCase() + "%");
		if (applicationReference != null && !applicationReference.isBlank()) {
			try {
				query.setParameter("applicationId", Long.parseLong(applicationReference.trim()));
			} catch (NumberFormatException e) {
				query.setParameter("applicationReferenceType", applicationReference.trim());
			}
		}
		if (applicationType != null && !applicationType.isBlank()) query.setParameter("type", applicationType);
		if (paymentStatus != null && !paymentStatus.isBlank()) query.setParameter("status", paymentStatus);
		if (from != null) query.setParameter("from", from);
		if (to != null) query.setParameter("to", to);
		if (refundStatus != null && !refundStatus.isBlank()) query.setParameter("refundStatus", refundStatus);
		return query.getResultList();
	}

	@Override
	public List<Refund> listRefunds(long paymentId) {
		return em.createQuery("select r from Refund r where r.paymentId = :id order by r.createdAt desc",
				Refund.class).setParameter("id", paymentId).getResultList();
	}

	@Override
	public long sumSuccessfulPayments() {
		List<Long> sums = em.createQuery("select coalesce(sum(p.amountMinor), 0) from Payment p "
				+ "where p.paymentStatus = 'SUCCEEDED'", Long.class).getResultList();
		return sums.isEmpty() || sums.get(0) == null ? 0 : sums.get(0);
	}

	@Override
	public long sumRefunds() {
		List<Long> sums = em.createQuery("select coalesce(sum(r.amountMinor), 0) from Refund r "
				+ "where r.refundStatus = 'SUCCEEDED'", Long.class).getResultList();
		return sums.isEmpty() || sums.get(0) == null ? 0 : sums.get(0);
	}

	@Override
	public long countByStatus(String status) {
		return count(em.createQuery("select count(p) from Payment p where p.paymentStatus = :status", Long.class)
				.setParameter("status", status));
	}

	@Override
	@Transactional
	public Refund createRefund(Payment payment, long amountMinor, String reason, long initiatedBy) {
		Payment locked = em.find(Payment.class, payment.getPaymentId(), LockModeType.PESSIMISTIC_WRITE);
		if (locked == null || !locked.isSucceeded()) throw new IllegalStateException("Only successful payments can be refunded.");
		long inFlight = count(em.createQuery("select count(r) from Refund r where r.paymentId = :id "
				+ "and r.refundStatus in ('PENDING','PROCESSING')", Long.class).setParameter("id", locked.getPaymentId()));
		if (inFlight > 0) throw new IllegalStateException("An earlier refund requires confirmation before another can be submitted.");
		long reserved = sumReservedAndSucceededRefunds(locked.getPaymentId());
		if (amountMinor <= 0 || reserved > locked.getAmountMinor() || amountMinor > locked.getAmountMinor() - reserved) {
			throw new IllegalArgumentException("Refund exceeds the original payment.");
		}
		Date now = new Date();
		Refund refund = new Refund();
		refund.setPaymentId(locked.getPaymentId());
		refund.setAmountMinor(amountMinor);
		refund.setCurrency(Payment.EUR);
		refund.setRefundStatus(Refund.PENDING);
		refund.setRefundReason(reason);
		refund.setInitiatedBy(initiatedBy);
		refund.setCreatedAt(now);
		refund.setUpdatedAt(now);
		em.persist(refund);
		em.flush();
		return refund;
	}

	@Override
	public Refund findRefundById(long refundId) {
		return em.find(Refund.class, refundId);
	}

	@Override
	public Refund findRefundByStripeId(String stripeRefundId) {
		List<Refund> found = em.createQuery("select r from Refund r where r.stripeRefundId = :id", Refund.class)
				.setParameter("id", stripeRefundId).getResultList();
		return found.isEmpty() ? null : found.get(0);
	}

	@Override
	@Transactional
	public void markRefundSubmitted(Refund refund, String stripeRefundId) {
		Refund locked = em.find(Refund.class, refund.getRefundId(), LockModeType.PESSIMISTIC_WRITE);
		if (locked == null) return;
		if (locked.getStripeRefundId() != null && !locked.getStripeRefundId().equals(stripeRefundId)) {
			throw new IllegalStateException("Refund already has a different Stripe ID.");
		}
		locked.setStripeRefundId(stripeRefundId);
		if (Refund.PENDING.equals(locked.getRefundStatus())) locked.setRefundStatus(Refund.PROCESSING);
		locked.setUpdatedAt(new Date());
	}

	@Override
	@Transactional
	public void markRefundStatus(Refund refund, String status) {
		Refund locked = em.find(Refund.class, refund.getRefundId(), LockModeType.PESSIMISTIC_WRITE);
		if (locked == null) return;
		if (Refund.SUCCEEDED.equals(locked.getRefundStatus()) && !Refund.SUCCEEDED.equals(status)) {
			if (Refund.FAILED.equals(status) || Refund.CANCELLED.equals(status)) {
				throw new IllegalStateException("A previously successful refund changed status; Stripe reconciliation is required.");
			}
			return;
		}
		Date now = new Date();
		locked.setRefundStatus(status);
		locked.setUpdatedAt(now);
		if (Refund.SUCCEEDED.equals(status)) locked.setCompletedAt(now);
	}

	@Override
	@Transactional
	public Refund recordVerifiedRefund(long refundId, String stripeRefundId, String status) {
		Refund locked = em.find(Refund.class, refundId, LockModeType.PESSIMISTIC_WRITE);
		if (locked == null) throw new IllegalArgumentException("Refund does not exist.");
		if (locked.getStripeRefundId() != null && !locked.getStripeRefundId().equals(stripeRefundId)) {
			throw new IllegalStateException("Refund already has a different Stripe ID.");
		}
		String current = locked.getRefundStatus();
		if ((Refund.SUCCEEDED.equals(current) || Refund.FAILED.equals(current) || Refund.CANCELLED.equals(current))
				&& !current.equals(status)) {
			throw new IllegalStateException("A terminal refund status changed; manual investigation is required.");
		}
		Date now = new Date();
		locked.setStripeRefundId(stripeRefundId);
		locked.setRefundStatus(status);
		locked.setUpdatedAt(now);
		if (Refund.SUCCEEDED.equals(status) && locked.getCompletedAt() == null) locked.setCompletedAt(now);
		em.flush();
		return locked;
	}

	@Override
	public long sumReservedAndSucceededRefunds(long paymentId) {
		List<Long> sums = em.createQuery("select coalesce(sum(r.amountMinor), 0) from Refund r "
				+ "where r.paymentId = :id and r.refundStatus in ('PENDING','PROCESSING','SUCCEEDED')",
				Long.class).setParameter("id", paymentId).getResultList();
		return sums.isEmpty() || sums.get(0) == null ? 0 : sums.get(0);
	}

	@Override
	@Transactional
	public StripeWebhookEvent findWebhookEvent(String stripeEventId) {
		List<StripeWebhookEvent> found = em.createQuery("select e from StripeWebhookEvent e "
				+ "where e.stripeEventId = :id", StripeWebhookEvent.class)
				.setParameter("id", stripeEventId).setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
		return found.isEmpty() ? null : found.get(0);
	}

	@Override
	@Transactional
	public StripeWebhookEvent createOrGetWebhookEvent(String stripeEventId, String eventType) {
		StripeWebhookEvent existing = findWebhookEvent(stripeEventId);
		if (existing != null) return existing;
		StripeWebhookEvent event = new StripeWebhookEvent();
		event.setStripeEventId(stripeEventId);
		event.setEventType(eventType);
		event.setProcessingStatus(StripeWebhookEvent.RECEIVED);
		event.setReceivedAt(new Date());
		em.persist(event);
		em.flush();
		return event;
	}

	@Override
	@Transactional
	public void markWebhookProcessed(StripeWebhookEvent event) {
		StripeWebhookEvent locked = em.find(StripeWebhookEvent.class, event.getEventId(), LockModeType.PESSIMISTIC_WRITE);
		if (locked == null) return;
		locked.setProcessingStatus(StripeWebhookEvent.PROCESSED);
		locked.setProcessedAt(new Date());
		locked.setErrorMessage(null);
	}

	@Override
	@Transactional
	public void markWebhookFailed(StripeWebhookEvent event, String errorMessage) {
		StripeWebhookEvent locked = em.find(StripeWebhookEvent.class, event.getEventId(), LockModeType.PESSIMISTIC_WRITE);
		if (locked == null) return;
		locked.setProcessingStatus(StripeWebhookEvent.FAILED);
		locked.setProcessedAt(new Date());
		locked.setErrorMessage(errorMessage);
	}
}
