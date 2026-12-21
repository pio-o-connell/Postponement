package com.postponementsystem.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Reassigns a postponement, or the oversight of a programme application, to another lecturer. */
public record ReassignmentRequest(
		@NotBlank(message = "The lecturer is required")
		String lecturerId,
		@NotBlank(message = "A reason for the reassignment is required")
		@Size(max = 1000, message = "The reason must not exceed 1000 characters")
		String reason) {
}
