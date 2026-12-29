package com.postponementsystem.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/** JSON view of a module offering: the CRN identifies it and every academic identifier is shown. */
public record ModuleDto(String programmeCode, String programmeName, int yearNumber, String moduleCode,
		String moduleName, int crn, String academicYear, int semesterNumber, String lecturerId,
		String lecturerName) {

	public static ModuleDto from(OfferingView o) {
		return new ModuleDto(o.programmeCode(), o.programmeName(), o.yearNumber(), o.moduleCode(), o.moduleName(),
				o.crn(), o.academicYear(), o.semesterNumber(), o.lecturerId(), o.lecturerName());
	}

	/** Body of POST /api/modules: every selection is explicit. */
	public record Request(
			@NotBlank(message = "The programme is required") String programmeCode,
			@Min(value = 1, message = "The programme year is required") int yearNumber,
			@NotBlank(message = "The module code is required") String moduleCode,
			@NotBlank(message = "The academic year is required") String academicYear,
			@Min(value = 1, message = "The semester is required") int semesterNumber,
			@Min(value = 1, message = "The CRN must be a positive number") int crn,
			@NotBlank(message = "The lecturer is required") String lecturerId) {
	}

	/** Body of PUT /api/modules/{crn}: the lecturer and the academic year/semester of the offering. */
	public record UpdateRequest(
			String lecturerId,
			@NotBlank(message = "The academic year is required") String academicYear,
			@Min(value = 1, message = "The semester is required") int semesterNumber) {
	}
}
