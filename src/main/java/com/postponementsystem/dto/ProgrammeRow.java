package com.postponementsystem.dto;

/** A programme as users see it: name, code, duration, coordinator name and module count, no internal ids. */
public record ProgrammeRow(String code, String name, int numYears, String coordinatorId, String coordinatorName,
		long moduleCount) {
}
