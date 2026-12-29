package com.postponementsystem.domain.academic;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A real programme (one row regardless of duration); its years are {@link ProgrammeYear} rows. */
@Entity(name = "AcademicProgramme")
@Table(name = "academic_programme")
public class AcademicProgramme {
	@Id
	@Column(name = "Programme_ID")
	private String programmeId;
	@Column(name = "Programme_Name")
	private String programmeName;
	@Column(name = "Num_Years")
	private int numYears;
	@Column(name = "Coordinator_ID")
	private String coordinatorId;
	@Column(name = "Archived_At")
	private LocalDateTime archivedAt;

	protected AcademicProgramme() {
	}

	public AcademicProgramme(String programmeId, String programmeName, int numYears, String coordinatorId) {
		this.programmeId = programmeId;
		this.programmeName = programmeName;
		this.numYears = numYears;
		this.coordinatorId = coordinatorId;
	}

	public String getProgrammeId() { return programmeId; }
	public String getProgrammeName() { return programmeName; }
	public int getNumYears() { return numYears; }
	public String getCoordinatorId() { return coordinatorId; }
	public LocalDateTime getArchivedAt() { return archivedAt; }
}
