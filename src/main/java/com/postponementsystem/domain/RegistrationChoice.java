package com.postponementsystem.domain;

/** One module a student is registered for, with readable names, used to create postponements administratively. */
public class RegistrationChoice {

	private String studentId;
	private String studentName;
	private int crn;
	private String moduleName;
	private String programmeId;

	public String getStudentId() {
		return studentId;
	}

	public void setStudentId(String studentId) {
		this.studentId = studentId;
	}

	public String getStudentName() {
		return studentName;
	}

	public void setStudentName(String studentName) {
		this.studentName = studentName;
	}

	public int getCrn() {
		return crn;
	}

	public void setCrn(int crn) {
		this.crn = crn;
	}

	public String getModuleName() {
		return moduleName;
	}

	public void setModuleName(String moduleName) {
		this.moduleName = moduleName;
	}

	public String getProgrammeId() {
		return programmeId;
	}

	public void setProgrammeId(String programmeId) {
		this.programmeId = programmeId;
	}

	/** The value submitted by the selection list; the identifiers are resolved and validated on the server. */
	public String getChoiceValue() {
		return studentId + ":" + crn;
	}
}
