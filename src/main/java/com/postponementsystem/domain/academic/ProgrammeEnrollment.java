package com.postponementsystem.domain.academic;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A student's enrolment on a programme, in a particular programme year. */
@Entity(name = "ProgrammeEnrollment")
@Table(name = "programme_enrollment")
public class ProgrammeEnrollment {
	public static final String ACTIVE = "ACTIVE";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Enrollment_ID")
	private Integer enrollmentId;
	@Column(name = "Student_ID")
	private String studentId;
	@Column(name = "Programme_ID")
	private String programmeId;
	@Column(name = "Programme_Year_ID")
	private int programmeYearId;
	@Column(name = "Start_Date")
	private LocalDate startDate;
	@Column(name = "End_Date")
	private LocalDate endDate;
	@Column(name = "Enrollment_Status")
	private String enrollmentStatus = ACTIVE;

	protected ProgrammeEnrollment() {
	}

	public ProgrammeEnrollment(String studentId, String programmeId, int programmeYearId, LocalDate startDate) {
		this.studentId = studentId;
		this.programmeId = programmeId;
		this.programmeYearId = programmeYearId;
		this.startDate = startDate;
	}

	public Integer getEnrollmentId() { return enrollmentId; }
	public String getStudentId() { return studentId; }
	public String getProgrammeId() { return programmeId; }
	public int getProgrammeYearId() { return programmeYearId; }
	public LocalDate getStartDate() { return startDate; }
	public LocalDate getEndDate() { return endDate; }
	public String getEnrollmentStatus() { return enrollmentStatus; }
}
