package com.postponementsystem.domain.academic;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Links a legacy postponement to the module registration it relates to. */
@Entity(name = "PostponementAcademicLink")
@Table(name = "postponement_academic_link")
public class PostponementAcademicLink {
	@Id
	@Column(name = "Pos_ID")
	private int posId;
	@Column(name = "Registration_ID")
	private int registrationId;

	protected PostponementAcademicLink() {
	}

	public PostponementAcademicLink(int posId, int registrationId) {
		this.posId = posId;
		this.registrationId = registrationId;
	}

	public int getPosId() { return posId; }
	public int getRegistrationId() { return registrationId; }
}
