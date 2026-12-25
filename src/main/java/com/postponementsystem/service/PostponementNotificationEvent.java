package com.postponementsystem.service;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import org.springframework.context.ApplicationEvent;

/** Carries a committed business-event notification to the transient SSE publisher. */
public class PostponementNotificationEvent extends ApplicationEvent {

	private final String eventType;
	private final Integer applicationId;
	private final String studentId;
	private final String status;
	private final String message;
	private final Set<String> recipients;
	private final Set<String> roles;

	public PostponementNotificationEvent(Object source, String eventType, Integer applicationId,
			String studentId, String status, String message, Set<String> recipients, Set<String> roles) {
		super(source);
		this.eventType = eventType;
		this.applicationId = applicationId;
		this.studentId = studentId;
		this.status = status;
		this.message = message;
		this.recipients = Collections.unmodifiableSet(new HashSet<String>(recipients));
		this.roles = Collections.unmodifiableSet(new HashSet<String>(roles));
	}

	public String getEventType() {
		return eventType;
	}

	public Integer getApplicationId() {
		return applicationId;
	}

	public String getStudentId() {
		return studentId;
	}

	public String getStatus() {
		return status;
	}

	public String getMessage() {
		return message;
	}

	public Set<String> getRecipients() {
		return recipients;
	}

	public Set<String> getRoles() {
		return roles;
	}
}
