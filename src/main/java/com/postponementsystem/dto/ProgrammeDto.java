package com.postponementsystem.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** JSON view of a programme: code, name, duration and coordinator. */
public record ProgrammeDto(String programmeCode, String programmeName, int numYears, String coordinatorId,
		String coordinatorName, long moduleCount) {

	public static ProgrammeDto from(ProgrammeRow p) {
		return new ProgrammeDto(p.code(), p.name(), p.numYears(), p.coordinatorId(), p.coordinatorName(),
				p.moduleCount());
	}

	/** Body of POST /api/programmes. */
	public record CreateRequest(
			@NotBlank(message = "The programme code is required")
			@Size(min = 3, max = 10, message = "A programme code must have 3 to 10 characters")
			String programmeCode,
			@NotBlank(message = "The programme name is required") String programmeName,
			@Min(value = 1, message = "The Number of Years must be at least 1")
			@Max(value = 5, message = "The Number of Years must be a  maximum of 5")
			int numYears,
			String coordinatorId) {
	}

	/** Body of PUT /api/programmes/{code}. */
	public record UpdateRequest(
			@NotBlank(message = "The programme name is required") String programmeName,
			@Min(value = 1, message = "The Number of Years must be at least 1")
			@Max(value = 5, message = "The Number of Years must be a  maximum of 5")
			int numYears,
			String coordinatorId) {
	}
}
