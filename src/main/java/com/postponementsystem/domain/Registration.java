package com.postponementsystem.domain;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A student's registration for a module (by CRN); primary key (Student_ID, CRN). */
@Entity
@Table(name = "registration")
@IdClass(Registration.Key.class)
public class Registration {

	/** Composite primary key of the registration table. */
	public static class Key implements Serializable {
		private static final long serialVersionUID = 1L;
		private String studentId;
		private int crnNumber;

		public Key() {
		}

		public Key(String studentId, int crnNumber) {
			this.studentId = studentId;
			this.crnNumber = crnNumber;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Key key && crnNumber == key.crnNumber && Objects.equals(studentId, key.studentId);
		}

		@Override
		public int hashCode() {
			return Objects.hash(studentId, crnNumber);
		}
	}

	@Id
	@Column(name = "Student_ID")
	private String studentId;
	@Id
	@Column(name = "CRN")
	private int crnNumber;
	@Column(name = "Programme_ID")
	private String programmeId;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Student_ID", insertable = false, updatable = false)
	private Student student;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Programme_ID", insertable = false, updatable = false)
	private Programme programme;
	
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

	/** Read-only association to the registered student (lazy). */
	public Student getStudent() {
		return student;
	}

	/** Read-only association to the programme year record (lazy). */
	public Programme getProgramme() {
		return programme;
	}
	
}

