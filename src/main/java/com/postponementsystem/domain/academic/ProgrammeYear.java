package com.postponementsystem.domain.academic;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity(name = "ProgrammeYear")
@Table(name = "programme_year")
public class ProgrammeYear {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Programme_Year_ID")
	private Integer programmeYearId;
	@Column(name = "Programme_ID")
	private String programmeId;
	@Column(name = "Year_Number")
	private int yearNumber;

	protected ProgrammeYear() {
	}

	public ProgrammeYear(String programmeId, int yearNumber) {
		this.programmeId = programmeId;
		this.yearNumber = yearNumber;
	}

	public Integer getProgrammeYearId() { return programmeYearId; }
	public String getProgrammeId() { return programmeId; }
	public int getYearNumber() { return yearNumber; }
}
