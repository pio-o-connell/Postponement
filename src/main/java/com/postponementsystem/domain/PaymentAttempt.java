package com.postponementsystem.domain;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

@Entity
@Table(name = "payment_attempts")
public class PaymentAttempt {
	public static final String PENDING = "PENDING";
	public static final String PAID = "PAID";
	public static final String FAILED = "FAILED";
	public static final String EXPIRED = "EXPIRED";
	public static final String CANCELLED = "CANCELLED";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Attempt_ID")
	private long attemptId;

	@Column(name = "Payment_ID", nullable = false)
	private long paymentId;

	@Column(name = "Stripe_Session_ID", unique = true, length = 255)
	private String stripeSessionId;

	@Column(name = "Stripe_Payment_Intent_ID", length = 255)
	private String stripePaymentIntentId;

	@Column(name = "Attempt_Status", nullable = false, length = 30)
	private String attemptStatus = PENDING;

	@Column(name = "Idempotency_Key", nullable = false, unique = true, length = 255)
	private String idempotencyKey;

	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Created_At", nullable = false)
	private Date createdAt;

	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Updated_At", nullable = false)
	private Date updatedAt;

	public long getAttemptId() { return attemptId; }
	public void setAttemptId(long attemptId) { this.attemptId = attemptId; }
	public long getPaymentId() { return paymentId; }
	public void setPaymentId(long paymentId) { this.paymentId = paymentId; }
	public String getStripeSessionId() { return stripeSessionId; }
	public void setStripeSessionId(String stripeSessionId) { this.stripeSessionId = stripeSessionId; }
	public String getStripePaymentIntentId() { return stripePaymentIntentId; }
	public void setStripePaymentIntentId(String stripePaymentIntentId) { this.stripePaymentIntentId = stripePaymentIntentId; }
	public String getAttemptStatus() { return attemptStatus; }
	public void setAttemptStatus(String attemptStatus) { this.attemptStatus = attemptStatus; }
	public String getIdempotencyKey() { return idempotencyKey; }
	public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
	public Date getCreatedAt() { return createdAt; }
	public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
	public Date getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(Date updatedAt) { this.updatedAt = updatedAt; }
}
