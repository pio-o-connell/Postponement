package com.postponementsystem.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.postponementsystem.domain.Programme;

/** JSON view of one programme year record (for example KCLDC_Y4). */
public record ProgrammeDto(String programmeId, int numYears, int progYear, String coordinatorId, boolean archived) {

	public static ProgrammeDto from(Programme p) {
		return new ProgrammeDto(p.getProgrammeId(), p.getNumYears(), p.getProgYear(), p.getCoordinatorId(),
				p.getArchivedAt() != null);
	}

	/** Body of POST /api/programmes: creates the year records and semesters of a new programme. */
	public record CreateRequest(
			@NotBlank(message = "The programme id is required")
			@Size(min = 5, max = 8, message = "A Programme id cannot have less than 5 characters or more than 8")
			String programmeId,
			@Min(value = 1, message = "The Number of Years must be at least 1")
			@Max(value = 5, message = "The Number of Years must be a  maximum of 5")
			int numYears,
			@NotBlank(message = "A coordinator is required")
			@Size(min = 4, max = 4, message = "A coordinator id must be 4 characters")
			String coordinatorId,
			@Pattern(regexp = "Jan|Sept", message = "The start month must be Jan or Sept")
			String startMonth) {
	}

	/** Body of PUT /api/programmes/{id}. */
	public record UpdateRequest(
			@Min(value = 1, message = "The Number of Years must be at least 1")
			@Max(value = 5, message = "The Number of Years must be a  maximum of 5")
			int numYears,
			@Min(value = 1, message = "The programme year must be at least 1")
			@Max(value = 10, message = "The programme year must be a  maximum of 10")
			int progYear,
			@Size(min = 4, max = 4, message = "A coordinator id must be 4 characters")
			String coordinatorId) {
	}
}
