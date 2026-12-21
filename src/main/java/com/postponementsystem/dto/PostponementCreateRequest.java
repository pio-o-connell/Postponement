package com.postponementsystem.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Administrative creation of a module or programme postponement; it is routed to the assigned lecturer(s). */
public record PostponementCreateRequest(
		@NotNull(message = "The application type is required")
		@Pattern(regexp = "MODULE|PROGRAMME", message = "The type must be MODULE or PROGRAMME")
		String type,
		@NotBlank(message = "The student is required")
		String studentId,
		Integer crn,
		String programmeId,
		@NotBlank(message = "The reason is required")
		@Size(max = 1000, message = "The reason must not exceed 1000 characters")
		String reason) {

	@AssertTrue(message = "The CRN of the module is required for a module postponement")
	public boolean isCrnProvidedForModule() {
		return !"MODULE".equals(type) || (crn != null && crn > 0);
	}
}
