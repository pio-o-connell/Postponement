package com.postponementsystem.domain.academic;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A student's registration for one module offering. Named AcademicRegistration to avoid the legacy Registration entity. */
@Entity(name = "AcademicRegistration")
@Table(name = "module_registration")
public class AcademicRegistration {
	public static final String ACTIVE = "ACTIVE";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Registration_ID")
	private Integer registrationId;
	@Column(name = "Enrollment_ID")
	private int enrollmentId;
	@Column(name = "Offering_ID")
	private int offeringId;
	@Column(name = "Registered_At")
	private LocalDateTime registeredAt;
	@Column(name = "Registration_Status")
	private String registrationStatus = ACTIVE;

	protected AcademicRegistration() {
	}

	public AcademicRegistration(int enrollmentId, int offeringId, LocalDateTime registeredAt) {
		this.enrollmentId = enrollmentId;
		this.offeringId = offeringId;
		this.registeredAt = registeredAt;
	}

	public Integer getRegistrationId() { return registrationId; }
	public int getEnrollmentId() { return enrollmentId; }
	public int getOfferingId() { return offeringId; }
	public LocalDateTime getRegisteredAt() { return registeredAt; }
	public String getRegistrationStatus() { return registrationStatus; }
}
