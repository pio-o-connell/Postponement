package com.postponementsystem.repository;

import java.util.List;

import com.postponementsystem.domain.Payment;
import com.postponementsystem.domain.PaymentAttempt;
import com.postponementsystem.domain.Refund;
import com.postponementsystem.domain.StripeWebhookEvent;

public interface PaymentDAO {
	Payment createObligation(String applicationType, long applicationId, String studentId, long amountMinor);
	Payment findByApplication(String applicationType, long applicationId);
	Payment findById(long paymentId);
	boolean sameStudent(String firstStudentId, String secondStudentId);
	List<Payment> listForStudent(String studentId);
	Payment findByAttemptSessionId(String sessionId);
	boolean hasSucceeded(String applicationType, long applicationId);
	PaymentAttempt reserveAttempt(long paymentId);
	void attachSession(long attemptId, String sessionId);
	PaymentAttempt findAttemptBySessionId(String sessionId);
	PaymentAttempt findLatestPendingAttempt(long paymentId);
	void markAttemptPaid(PaymentAttempt attempt, Payment payment, String paymentIntentId);
	boolean claimLecturerNotification(long paymentId);
	void finishLecturerNotification(long paymentId, String status);
	void markAttemptFailed(PaymentAttempt attempt, Payment payment, String status);
	void markPaymentSucceeded(Payment payment, String paymentIntentId);
	List<PaymentAttempt> listAttempts(long paymentId);
	List<Payment> listPayments();
	List<Payment> searchPayments(String studentId, String applicationReference,
			String applicationType, String paymentStatus, String refundStatus,
			java.util.Date from, java.util.Date to);
	List<Refund> listRefunds(long paymentId);
	long sumSuccessfulPayments();
	long sumRefunds();
	long countByStatus(String status);
	Refund createRefund(Payment payment, long amountMinor, String reason, long initiatedBy);
	Refund findRefundById(long refundId);
	Refund findRefundByStripeId(String stripeRefundId);
	void markRefundSubmitted(Refund refund, String stripeRefundId);
	void markRefundStatus(Refund refund, String status);
	Refund recordVerifiedRefund(long refundId, String stripeRefundId, String status);
	long sumReservedAndSucceededRefunds(long paymentId);
	StripeWebhookEvent findWebhookEvent(String stripeEventId);
	StripeWebhookEvent createOrGetWebhookEvent(String stripeEventId, String eventType);
	void markWebhookProcessed(StripeWebhookEvent event);
	void markWebhookFailed(StripeWebhookEvent event, String errorMessage);
}
