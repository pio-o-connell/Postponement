package com.postponementsystem.dto;

/**
 * An offering as users see it: every academic identifier that must be visible (programme name and code, year,
 * module name and code, CRN, academic year, semester, lecturer) and no internal database ids.
 */
public record OfferingView(String programmeCode, String programmeName, int yearNumber, String moduleCode,
		String moduleName, int crn, String academicYear, int semesterNumber, String lecturerId,
		String lecturerName) {
}
