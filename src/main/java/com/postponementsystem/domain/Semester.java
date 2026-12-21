package com.postponementsystem.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A semester of one programme year record; the programme association is a read-only view of Programme_ID. */
@Entity
@Table(name = "semester")
public class Semester {

	@Id
	@Column(name = "Semester_ID")
	private String semesterId;
	@Column(name = "Programme_ID")
	private String programmeId;
	@Column(name = "StartDate")
	private String startMonth;
	@Column(name = "FinishDate")
	private String endMonth;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Programme_ID", insertable = false, updatable = false)
	private Programme programme;

	public Semester() {
		// Blank Constructor
	}

	public Semester(String semesterId, String programmeId, String startMonth,
			String endMonth) {
		super();
		this.semesterId = semesterId;
		this.programmeId = programmeId;
		this.startMonth = startMonth;
		this.endMonth = endMonth;
	}

	public String getSemesterId() {
		return semesterId;
	}

	public void setSemesterId(String semesterId) {
		this.semesterId = semesterId;
	}

	public String getProgrammeId() {
		return programmeId;
	}

	public void setProgrammeId(String programmeId) {
		this.programmeId = programmeId;
	}

	public String getStartMonth() {
		return startMonth;
	}

	public void setStartMonth(String startMonth) {
		this.startMonth = startMonth;
	}

	public String getEndMonth() {
		return endMonth;
	}

	public void setEndMonth(String endMonth) {
		this.endMonth = endMonth;
	}

	/** Read-only association to the programme year record (lazy). */
	public Programme getProgramme() {
		return programme;
	}

}

