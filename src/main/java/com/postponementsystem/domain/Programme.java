package com.postponementsystem.domain;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** One year record of a programme (for example KCLDC_Y4); the coordinator association is a read-only view of Coord_ID. */
@Entity
@Table(name = "programme")
public class Programme {
	@Id
	@Column(name = "Programme_ID")
	@Size(min=5, max=8, message="A Programme id cannot have less than 5 characters or more than 8")
	private String programmeId;
	@NotNull 
	@Min(value=1, message="The Number of Years must be at least 1") 
	@Max(value=5, message="The Number of Years must be a  maximum of 5") 
	@Column(name = "Num_Years")
	private int numYears;
	@Size(min=4, max=4, message="A coordinator id must be 4 characters")
	@Column(name = "Coord_ID")
	private String coordinatorId;
	@NotNull 
	@Min(value=1, message="The programme year must be at least 1") 
	@Max(value=10, message="The programme year must be a  maximum of 10") 
	@Column(name = "Prog_Year")
	private int progYear;
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Archived_At")
	private Date archivedAt;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Coord_ID", insertable = false, updatable = false)
	private Lecturer coordinator;

	public Programme() {
		// Blank Contructor
	}

	public Programme(String programmeId, int numYears, String coordinatorId, int progYear) {
		super();
		this.programmeId = programmeId;
		this.numYears = numYears;
		this.coordinatorId = coordinatorId;
		this.progYear = progYear;
	}

	public String getProgrammeId() {
		return programmeId;
	}

	public void setProgrammeId(String programmeId) {
		this.programmeId = programmeId;
	}

	public int getNumYears() {
		return numYears;
	}

	public void setNumYears(int numYears) {
		this.numYears = numYears;
	}

	public String getCoordinatorId() {
		return coordinatorId;
	}

	public void setCoordinatorId(String coordinatorId) {
		this.coordinatorId = coordinatorId;
	}


	public int getProgYear() {
		return progYear;
	}

	public void setProgYear(int progYear) {
		this.progYear = progYear;
	}

	public Date getArchivedAt() {
		return archivedAt;
	}

	public void setArchivedAt(Date archivedAt) {
		this.archivedAt = archivedAt;
	}

	/** Read-only association to the coordinating lecturer (lazy; null when unassigned). */
	public Lecturer getCoordinator() {
		return coordinator;
	}

}

