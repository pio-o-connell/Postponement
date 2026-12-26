package com.postponementsystem.domain;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

@Entity
@Table(name = "stripe_webhook_events")
public class StripeWebhookEvent {
	public static final String RECEIVED = "RECEIVED";
	public static final String PROCESSED = "PROCESSED";
	public static final String FAILED = "FAILED";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Event_ID")
	private long eventId;

	@Column(name = "Stripe_Event_ID", nullable = false, unique = true, length = 255)
	private String stripeEventId;

	@Column(name = "Event_Type", nullable = false, length = 150)
	private String eventType;

	@Column(name = "Processing_Status", nullable = false, length = 30)
	private String processingStatus = RECEIVED;

	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Received_At", nullable = false)
	private Date receivedAt;

	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Processed_At")
	private Date processedAt;

	@Lob
	@Column(name = "Error_Message")
	private String errorMessage;

	public long getEventId() { return eventId; }
	public void setEventId(long eventId) { this.eventId = eventId; }
	public String getStripeEventId() { return stripeEventId; }
	public void setStripeEventId(String stripeEventId) { this.stripeEventId = stripeEventId; }
	public String getEventType() { return eventType; }
	public void setEventType(String eventType) { this.eventType = eventType; }
	public String getProcessingStatus() { return processingStatus; }
	public void setProcessingStatus(String processingStatus) { this.processingStatus = processingStatus; }
	public Date getReceivedAt() { return receivedAt; }
	public void setReceivedAt(Date receivedAt) { this.receivedAt = receivedAt; }
	public Date getProcessedAt() { return processedAt; }
	public void setProcessedAt(Date processedAt) { this.processedAt = processedAt; }
	public String getErrorMessage() { return errorMessage; }
	public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
