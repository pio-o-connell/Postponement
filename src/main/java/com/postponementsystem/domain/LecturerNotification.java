package com.postponementsystem.domain;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** What one lecturer is told about a newly submitted application: only the modules assigned to them. */
public class LecturerNotification {

	private final Lecturer lecturer;
	private final String studentId;
	private final String studentName;
	private final String applicationType;
	private final String programmeId;
	private final Date submittedAt;
	private final List<String> moduleNames = new ArrayList<String>();

	public LecturerNotification(Lecturer lecturer, String studentId, String studentName, String applicationType,
			String programmeId, Date submittedAt) {
		this.lecturer = lecturer;
		this.studentId = studentId;
		this.studentName = studentName;
		this.applicationType = applicationType;
		this.programmeId = programmeId;
		this.submittedAt = submittedAt;
	}

	public Lecturer getLecturer() {
		return lecturer;
	}

	public String getStudentId() {
		return studentId;
	}

	public String getStudentName() {
		return studentName;
	}

	/** "MODULE" or "PROGRAMME". */
	public String getApplicationType() {
		return applicationType;
	}

	public String getProgrammeId() {
		return programmeId;
	}

	public Date getSubmittedAt() {
		return submittedAt;
	}

	public List<String> getModuleNames() {
		return moduleNames;
	}
}
