package com.postponementsystem.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Administrative correction of a postponement: its reason and/or its recorded status. Changing the status
 * requires a correction reason, and the previous values are preserved in the history.
 */
public record PostponementCorrectionRequest(
		@Size(max = 1000, message = "The reason must not exceed 1000 characters")
		String reason,
		@Pattern(regexp = "PENDING|APPROVED|REJECTED|WITHDRAWN", message = "Unknown status")
		String status,
		@Size(max = 1000, message = "The rejection reason must not exceed 1000 characters")
		String rejectionReason,
		@Size(max = 1000, message = "The correction reason must not exceed 1000 characters")
		String correctionReason) {

	/** The value stored by the existing service layer for the status. */
	public String legacyStatus() {
		if (status == null) {
			return null;
		}
		return switch (status) {
			case "APPROVED" -> "True";
			case "REJECTED" -> "Rejected";
			case "WITHDRAWN" -> "Withdrawn";
			default -> "False";
		};
	}
}
