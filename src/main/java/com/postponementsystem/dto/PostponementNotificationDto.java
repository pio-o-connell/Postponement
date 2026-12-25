package com.postponementsystem.dto;

import java.time.Instant;

/** Safe JSON payload sent to browsers through Server-Sent Events. */
public record PostponementNotificationDto(
		String event,
		Integer applicationId,
		String status,
		String message,
		Instant occurredAt) {
}
