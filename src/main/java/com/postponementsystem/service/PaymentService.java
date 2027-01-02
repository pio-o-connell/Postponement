package com.postponementsystem.service;

import java.util.Date;
import java.util.List;

import com.postponementsystem.domain.Payment;
import com.postponementsystem.domain.PaymentAttempt;
import com.postponementsystem.domain.Refund;
import com.postponementsystem.domain.StripeWebhookEvent;
import com.postponementsystem.domain.Postponement;

public interface PaymentService {
	Payment createObligation(String applicationType, long applicationId, String studentId);
	Payment getObligation(String applicationType, long applicationId);
	Payment getForStudent(long paymentId, String studentId);
	List<Payment> listForStudent(String studentId);
	boolean hasSucceeded(String applicationType, long applicationId);
	String createCheckoutSession(String applicationType, long applicationId, String studentId, String successUrl,
			String cancellationUrl);
	boolean confirmCheckoutReturn(String applicationType, long applicationId, String studentId, String sessionId);
	boolean reconcileCheckout(long paymentId, long attemptId);
	void resolveLecturerNotification(long paymentId, String resolution, boolean checkedDelivery);
	List<PaymentAttempt> listAttempts(long paymentId, String studentId);
	List<Payment> listAll();
	List<Payment> search(String studentId, String applicationReference, String applicationType,
			String paymentStatus, String refundStatus, Date from, Date to);
	Payment getPayment(long paymentId);
	List<Refund> listRefunds(long paymentId);
	Refund initiateRefund(long paymentId, long amountMinor, String reason);
	Refund reconcileRefund(long paymentId, long refundId, String stripeRefundId);
	void processVerifiedWebhook(com.stripe.model.Event event);
	void markCheckoutFailed(String sessionId, String status);
	long sumSuccessfulPayments();
	long sumRefunds();
	long countOutstanding();
	long countFailed();
	long countAwaitingConfirmation();
	Postponement getApplicationForStudent(String applicationType, long applicationId, String studentId);
}
