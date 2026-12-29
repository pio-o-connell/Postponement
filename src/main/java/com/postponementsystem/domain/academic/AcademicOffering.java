package com.postponementsystem.domain.academic;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One delivery of a module (CRN, year, semester, lecturer). Named AcademicOffering because the legacy
 * {@code Module} entity already uses the entity name "ModuleOffering".
 */
@Entity(name = "AcademicOffering")
@Table(name = "module_offering")
public class AcademicOffering {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Offering_ID")
	private Integer offeringId;
	@Column(name = "Programme_Module_ID")
	private int programmeModuleId;
	@Column(name = "Programme_Year_ID")
	private int programmeYearId;
	@Column(name = "Semester_ID")
	private int semesterId;
	@Column(name = "CRN")
	private int crn;
	@Column(name = "Lecturer_ID")
	private String lecturerId;
	@Column(name = "Archived_At")
	private LocalDateTime archivedAt;

	protected AcademicOffering() {
	}

	public AcademicOffering(int programmeModuleId, int programmeYearId, int semesterId, int crn, String lecturerId) {
		this.programmeModuleId = programmeModuleId;
		this.programmeYearId = programmeYearId;
		this.semesterId = semesterId;
		this.crn = crn;
		this.lecturerId = lecturerId;
	}

	public Integer getOfferingId() { return offeringId; }
	public int getProgrammeModuleId() { return programmeModuleId; }
	public int getProgrammeYearId() { return programmeYearId; }
	public int getSemesterId() { return semesterId; }
	public int getCrn() { return crn; }
	public String getLecturerId() { return lecturerId; }
	public LocalDateTime getArchivedAt() { return archivedAt; }
}
