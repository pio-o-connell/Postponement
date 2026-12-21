package com.postponementsystem.domain;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "lecturer")
@AttributeOverride(name = "email", column = @Column(name = "Lecturer_Email"))
public class Lecturer extends Person {

	@Id
	@Column(name = "Lect_ID")
	@Size(min=2, max=4, message="Lecturer id must be not less than two and not more than four characters")
	private String lectId;

	public Lecturer() {
		// blank constructor
	}

	public Lecturer(String lectId, String firstName, String lastName,
			String email) {
		super(firstName, lastName, email);
		this.lectId = lectId;

	}

	public String getLectId() {
		return lectId;
	}

	public void setLectId(String lectId) {
		this.lectId = lectId;
	}

	@Override
	public String toString() {
		return "Lecturer [LectId=" + getLectId() + ", FirstName="
				+ getFirstName() + ", LastName=" + getLastName() + ", Email="
				+ getEmail() + "]";
	}

}
