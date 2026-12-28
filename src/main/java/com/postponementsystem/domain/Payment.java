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
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "payments", uniqueConstraints = @UniqueConstraint(
		name = "uk_payment_application", columnNames = { "Application_Type", "Application_ID" }))
public class Payment {
	public static final String PENDING = "PENDING";
	public static final String PROCESSING = "PROCESSING";
	public static final String SUCCEEDED = "SUCCEEDED";
	public static final String FAILED = "FAILED";
	public static final String EXPIRED = "EXPIRED";
	public static final String CANCELLED = "CANCELLED";
	public static final String EUR = "EUR";
	public static final String NOTIFICATION_PENDING = "PENDING";
	public static final String NOTIFICATION_CLAIMED = "CLAIMED";
	public static final String NOTIFICATION_SENT = "SENT";
	public static final String NOTIFICATION_FAILED = "FAILED";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Payment_ID")
	private long paymentId;

	@Column(name = "Application_ID", nullable = false)
	private long applicationId;

	@Column(name = "Application_Type", nullable = false, length = 20)
	private String applicationType;

	@Column(name = "Student_ID", nullable = false, length = 10)
	private String studentId;

	@Column(name = "Amount_Minor", nullable = false)
	private long amountMinor;

	@Column(name = "Currency", nullable = false, length = 3)
	private String currency = EUR;

	@Column(name = "Payment_Status", nullable = false, length = 30)
	private String paymentStatus = PENDING;

	@Column(name = "Lecturer_Notification_Status", nullable = false, length = 20)
	private String lecturerNotificationStatus = NOTIFICATION_PENDING;

	@Column(name = "Stripe_Payment_Intent_ID", length = 255)
	private String stripePaymentIntentId;

	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Created_At", nullable = false)
	private Date createdAt;

	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Paid_At")
	private Date paidAt;

	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Updated_At", nullable = false)
	private Date updatedAt;

	public long getPaymentId() { return paymentId; }
	public void setPaymentId(long paymentId) { this.paymentId = paymentId; }
	public long getApplicationId() { return applicationId; }
	public void setApplicationId(long applicationId) { this.applicationId = applicationId; }
	public String getApplicationType() { return applicationType; }
	public void setApplicationType(String applicationType) { this.applicationType = applicationType; }
	public String getStudentId() { return studentId; }
	public void setStudentId(String studentId) { this.studentId = studentId; }
	public long getAmountMinor() { return amountMinor; }
	public void setAmountMinor(long amountMinor) { this.amountMinor = amountMinor; }
	public String getCurrency() { return currency; }
	public void setCurrency(String currency) { this.currency = currency; }
	public String getPaymentStatus() { return paymentStatus; }
	public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
	public String getLecturerNotificationStatus() { return lecturerNotificationStatus; }
	public void setLecturerNotificationStatus(String status) { this.lecturerNotificationStatus = status; }
	public String getStripePaymentIntentId() { return stripePaymentIntentId; }
	public void setStripePaymentIntentId(String stripePaymentIntentId) { this.stripePaymentIntentId = stripePaymentIntentId; }
	public Date getCreatedAt() { return createdAt; }
	public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
	public Date getPaidAt() { return paidAt; }
	public void setPaidAt(Date paidAt) { this.paidAt = paidAt; }
	public Date getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(Date updatedAt) { this.updatedAt = updatedAt; }

	public boolean isSucceeded() { return SUCCEEDED.equalsIgnoreCase(paymentStatus); }
}
