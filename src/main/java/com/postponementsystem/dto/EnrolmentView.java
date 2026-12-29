package com.postponementsystem.dto;

/** A student's programme enrolment as users see it: programme name and code and the year, no internal ids. */
public record EnrolmentView(String studentId, String programmeCode, String programmeName, int yearNumber) {
}
