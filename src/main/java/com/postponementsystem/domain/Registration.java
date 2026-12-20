package com.postponementsystem.domain;

public class Registration {

	private String studentId;
	private int crnNumber;
	private String programmeId;
	
	public Registration(String studentId, int crnNumber, String programmeId) {
		super();
		this.studentId = studentId;
		this.crnNumber = crnNumber;
		this.programmeId = programmeId;
	}

	public Registration() {
		// TODO Auto-generated constructor stub
	}

	public String getStudentId() {
		return studentId;
	}

	public void setStudentId(String studentId) {
		this.studentId = studentId;
	}

	public int getCrnNumber() {
		return crnNumber;
	}

	public void setCrnNumber(int crnNumber) {
		this.crnNumber = crnNumber;
	}

	public String getProgrammeId() {
		return programmeId;
	}

	public void setProgrammeId(String programmeId) {
		this.programmeId = programmeId;
	}
	
}

