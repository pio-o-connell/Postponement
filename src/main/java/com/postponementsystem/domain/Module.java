package com.postponementsystem.domain;

import java.io.Serializable;
import java.util.Date;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.validation.constraints.Size;

/**
 * A module offering. The table's primary key is (Module_ID, CRN); the CRN is also unique on its own.
 * The lecturer and semester associations are read-only views of the foreign-key columns, which stay
 * the writable attributes so existing callers keep working with plain identifiers.
 */
@Entity(name = "ModuleOffering")
@Table(name = "modules")
@IdClass(Module.Key.class)
public class Module {

	/** Composite primary key of the modules table. */
	public static class Key implements Serializable {
		private static final long serialVersionUID = 1L;
		private String moduleId;
		private int crnNumber;

		public Key() {
		}

		public Key(String moduleId, int crnNumber) {
			this.moduleId = moduleId;
			this.crnNumber = crnNumber;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Key key && crnNumber == key.crnNumber && Objects.equals(moduleId, key.moduleId);
		}

		@Override
		public int hashCode() {
			return Objects.hash(moduleId, crnNumber);
		}
	}

	@Id
	@Column(name = "Module_ID")
	@Size(min=2, max=10, message="Module id must be not less than two and not more than 10 characters")
	private String moduleId;
	@Id
	@Column(name = "CRN")
	private int crnNumber;
	@Column(name = "Name")
	@Size(min=2, max=45, message="Module name must be not less than two and not more than 45 characters")
	private String name;
	@Column(name = "Lect_ID")
	private String lectId;
	@Column(name = "Semester_ID")
	private String semesterId;
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Archived_At")
	private Date archivedAt;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Lect_ID", insertable = false, updatable = false)
	private Lecturer lecturer;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Semester_ID", insertable = false, updatable = false)
	private Semester semester;
	
	public Module() {
		// Blank Constructor
	}


	public Module(String moduleId, int crnNumber, String name, String lectId,
			String semesterId) {
		super();
		this.moduleId = moduleId;
		this.crnNumber = crnNumber;
		this.name = name;
		this.lectId = lectId;
		this.semesterId = semesterId;
	}

	public String getModuleId() {
		return moduleId;
	}

	public void setModuleId(String moduleId) {
		this.moduleId = moduleId;
	}

	public int getCrnNumber() {
		return crnNumber;
	}

	public void setCrnNumber(int crnNumber) {
		this.crnNumber = crnNumber;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getLectId() {
		return lectId;
	}

	public void setLectId(String lectId) {
		this.lectId = lectId;
	}

	public String getSemesterId() {
		return semesterId;
	}

	public void setSemesterId(String semesterId) {
		this.semesterId = semesterId;
	}

	public Date getArchivedAt() {
		return archivedAt;
	}

	public void setArchivedAt(Date archivedAt) {
		this.archivedAt = archivedAt;
	}

	/** Read-only association to the assigned lecturer (lazy; null when unassigned). */
	public Lecturer getLecturer() {
		return lecturer;
	}

	/** Read-only association to the semester the module belongs to (lazy). */
	public Semester getSemester() {
		return semester;
	}

}

