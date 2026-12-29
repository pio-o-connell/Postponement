package com.postponementsystem.domain.academic;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** An academic calendar year such as 2026/27, independent of any programme. */
@Entity(name = "AcademicYear")
@Table(name = "academic_year")
public class AcademicYear {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Academic_Year_ID")
	private Integer academicYearId;
	@Column(name = "Year_Name")
	private String yearName;
	@Column(name = "Start_Date")
	private LocalDate startDate;
	@Column(name = "End_Date")
	private LocalDate endDate;

	protected AcademicYear() {
	}

	public AcademicYear(String yearName, LocalDate startDate, LocalDate endDate) {
		this.yearName = yearName;
		this.startDate = startDate;
		this.endDate = endDate;
	}

	public Integer getAcademicYearId() { return academicYearId; }
	public String getYearName() { return yearName; }
	public LocalDate getStartDate() { return startDate; }
	public LocalDate getEndDate() { return endDate; }
}
