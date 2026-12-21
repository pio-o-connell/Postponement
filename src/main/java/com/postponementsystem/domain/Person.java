package com.postponementsystem.domain;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.validation.constraints.Size;

/** Shared mapping of the student and lecturer tables; the e-mail column is named by each subclass. */
@MappedSuperclass
public class Person {
	
	@Size(min=2, max=20, message="First name must be not less than two and not more than 30 characters")
	@Column(name = "Firstname")
	private String firstName;
	@Size(min=2, max=30, message="Last name must be not less than two and not more than 30 characters")
	@Column(name = "Surname")
	private String lastName;
	@Size (min=8, max=30, message="Email address must be not less than eight and not more than 30 characters")
	@Column(name = "Email")
	private String email;
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Archived_At")
	private Date archivedAt;

	public Person() {
		// Blank Contructor
	}

	public Person(String firstName, String lastName, String email) {
		super();
		this.firstName = firstName;
		this.lastName = lastName;
		this.email = email;
	}

	public String getFirstName() {
		return firstName;
	}

	public void setFirstName(String firstName) {
		this.firstName = firstName;
	}

	public String getLastName() {
		return lastName;
	}

	public void setLastName(String lastName) {
		this.lastName = lastName;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public Date getArchivedAt() {
		return archivedAt;
	}

	public void setArchivedAt(Date archivedAt) {
		this.archivedAt = archivedAt;
	}
}

