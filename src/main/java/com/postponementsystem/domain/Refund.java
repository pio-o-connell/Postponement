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
@Table(name = "refunds")
public class Refund {
	public static final String PENDING = "PENDING";
	public static final String PROCESSING = "PROCESSING";
	public static final String SUCCEEDED = "SUCCEEDED";
	public static final String FAILED = "FAILED";
	public static final String CANCELLED = "CANCELLED";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Refund_ID")
	private long refundId;

	@Column(name = "Payment_ID", nullable = false)
	private long paymentId;

	@Column(name = "Stripe_Refund_ID", unique = true, length = 255)
	private String stripeRefundId;

	@Column(name = "Amount_Minor", nullable = false)
	private long amountMinor;

	@Column(name = "Currency", nullable = false, length = 3)
	private String currency = "EUR";

	@Column(name = "Refund_Status", nullable = false, length = 30)
	private String refundStatus = PENDING;

	@Column(name = "Refund_Reason", length = 500)
	private String refundReason;

	@Column(name = "Initiated_By")
	private long initiatedBy;

	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Created_At", nullable = false)
	private Date createdAt;

	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Completed_At")
	private Date completedAt;

	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Updated_At", nullable = false)
	private Date updatedAt;

	public long getRefundId() { return refundId; }
	public void setRefundId(long refundId) { this.refundId = refundId; }
	public long getPaymentId() { return paymentId; }
	public void setPaymentId(long paymentId) { this.paymentId = paymentId; }
	public String getStripeRefundId() { return stripeRefundId; }
	public void setStripeRefundId(String stripeRefundId) { this.stripeRefundId = stripeRefundId; }
	public long getAmountMinor() { return amountMinor; }
	public void setAmountMinor(long amountMinor) { this.amountMinor = amountMinor; }
	public String getCurrency() { return currency; }
	public void setCurrency(String currency) { this.currency = currency; }
	public String getRefundStatus() { return refundStatus; }
	public void setRefundStatus(String refundStatus) { this.refundStatus = refundStatus; }
	public String getRefundReason() { return refundReason; }
	public void setRefundReason(String refundReason) { this.refundReason = refundReason; }
	public long getInitiatedBy() { return initiatedBy; }
	public void setInitiatedBy(long initiatedBy) { this.initiatedBy = initiatedBy; }
	public Date getCreatedAt() { return createdAt; }
	public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
	public Date getCompletedAt() { return completedAt; }
	public void setCompletedAt(Date completedAt) { this.completedAt = completedAt; }
	public Date getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(Date updatedAt) { this.updatedAt = updatedAt; }
}
