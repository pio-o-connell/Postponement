package com.postponementsystem.domain;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

/** One immutable entry in a postponement's history (submission, decision, reassignment, correction...). */
@Entity
@Table(name = "postponement_history")
public class PostponementHistory {

	public static final String SUBMITTED = "SUBMITTED";
	public static final String DOCUMENT_RECEIVED = "DOCUMENT_RECEIVED";
	public static final String DECIDED = "DECIDED";
	public static final String REASSIGNED = "REASSIGNED";
	public static final String CORRECTED = "CORRECTED";
	public static final String WITHDRAWN = "WITHDRAWN";
	public static final String ARCHIVED = "ARCHIVED";
	public static final String RESTORED = "RESTORED";
	public static final String CREATED_BY_ADMIN = "CREATED_BY_ADMIN";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "History_ID")
	private int historyId;
	@Column(name = "Pos_ID", nullable = false)
	private int posId;
	@Column(name = "Event_Type", nullable = false)
	private String eventType;
	@Column(name = "Actor")
	private String actor;
	@Column(name = "Previous_Value")
	private String previousValue;
	@Column(name = "New_Value")
	private String newValue;
	@Column(name = "Reason")
	private String reason;
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Created_At", nullable = false)
	private Date createdAt;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Pos_ID", insertable = false, updatable = false)
	private Postponement postponement;

	/** Read-only association to the postponement the entry belongs to (lazy). */
	public Postponement getPostponement() {
		return postponement;
	}

	public int getHistoryId() {
		return historyId;
	}

	public void setHistoryId(int historyId) {
		this.historyId = historyId;
	}

	public int getPosId() {
		return posId;
	}

	public void setPosId(int posId) {
		this.posId = posId;
	}

	public String getEventType() {
		return eventType;
	}

	public void setEventType(String eventType) {
		this.eventType = eventType;
	}

	public String getActor() {
		return actor;
	}

	public void setActor(String actor) {
		this.actor = actor;
	}

	public String getPreviousValue() {
		return previousValue;
	}

	public void setPreviousValue(String previousValue) {
		this.previousValue = previousValue;
	}

	public String getNewValue() {
		return newValue;
	}

	public void setNewValue(String newValue) {
		this.newValue = newValue;
	}

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
	}

	public Date getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Date createdAt) {
		this.createdAt = createdAt;
	}
}
