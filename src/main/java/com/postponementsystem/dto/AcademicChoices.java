package com.postponementsystem.dto;

import java.util.List;

/** The visible choices offered on academic forms; each carries its code so users never pick by hidden id. */
public record AcademicChoices(List<ProgrammeOption> programmes, List<ModuleOption> modules,
		List<SemesterOption> semesters, List<String> academicYears) {

	public record ProgrammeOption(String code, String name, int numYears) {
	}

	public record ModuleOption(String programmeCode, String code, String name) {
	}

	public record SemesterOption(String academicYear, int semesterNumber) {
	}
}
