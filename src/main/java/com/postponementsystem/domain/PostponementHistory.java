package com.postponementsystem.domain;

import java.util.Date;

/** One immutable entry in a postponement's history (submission, decision, reassignment, correction...). */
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

	private int historyId;
	private int posId;
	private String eventType;
	private String actor;
	private String previousValue;
	private String newValue;
	private String reason;
	private Date createdAt;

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
