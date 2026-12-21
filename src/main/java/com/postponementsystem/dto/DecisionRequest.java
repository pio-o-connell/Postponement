package com.postponementsystem.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A lecturer's (or administrator's) decision on a pending postponement. */
public record DecisionRequest(
		@NotBlank(message = "The decision is required")
		@Pattern(regexp = "APPROVED|REJECTED", message = "The decision must be APPROVED or REJECTED")
		String decision,
		@Size(max = 1000, message = "The rejection reason must not exceed 1000 characters")
		String rejectionReason) {

	@AssertTrue(message = "A reason is required when rejecting an application")
	public boolean isRejectionReasonProvided() {
		return !"REJECTED".equals(decision) || (rejectionReason != null && !rejectionReason.isBlank());
	}

	/** The value stored by the existing service layer for the decision. */
	public String legacyDecision() {
		return "APPROVED".equals(decision) ? "True" : "Rejected";
	}
}
