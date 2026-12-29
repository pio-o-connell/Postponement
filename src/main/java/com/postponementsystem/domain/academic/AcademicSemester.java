package com.postponementsystem.domain.academic;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity(name = "AcademicSemester")
@Table(name = "academic_semester")
public class AcademicSemester {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Semester_ID")
	private Integer semesterId;
	@Column(name = "Academic_Year_ID")
	private int academicYearId;
	@Column(name = "Semester_Number")
	private int semesterNumber;
	@Column(name = "Start_Date")
	private LocalDate startDate;
	@Column(name = "End_Date")
	private LocalDate endDate;

	protected AcademicSemester() {
	}

	public AcademicSemester(int academicYearId, int semesterNumber, LocalDate startDate, LocalDate endDate) {
		this.academicYearId = academicYearId;
		this.semesterNumber = semesterNumber;
		this.startDate = startDate;
		this.endDate = endDate;
	}

	public Integer getSemesterId() { return semesterId; }
	public int getAcademicYearId() { return academicYearId; }
	public int getSemesterNumber() { return semesterNumber; }
	public LocalDate getStartDate() { return startDate; }
	public LocalDate getEndDate() { return endDate; }
}
