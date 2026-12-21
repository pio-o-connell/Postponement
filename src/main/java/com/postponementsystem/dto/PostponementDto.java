package com.postponementsystem.dto;

import java.time.Instant;
import java.util.Date;

import com.postponementsystem.domain.Postponement;

/** JSON view of one postponement (module-level) record with the readable names shown in the interface. */
public record PostponementDto(
		int id,
		String applicationType,
		Integer groupId,
		String status,
		String statusLabel,
		String studentId,
		String studentName,
		String studentEmail,
		String lecturerId,
		String lecturerName,
		String programmeId,
		String moduleId,
		String moduleName,
		int crn,
		String reason,
		String decisionLecturerId,
		String decisionLecturerName,
		String rejectionReason,
		Instant submittedAt,
		Instant documentReceivedAt,
		Instant decisionAt,
		Instant withdrawnAt,
		Instant archivedAt,
		boolean archived) {

	public static PostponementDto from(Postponement p) {
		return new PostponementDto(p.getPosId(), p.getApplicationType(), p.getGroupId(), statusCode(p),
				p.getStatusLabel(), p.getStudentId(), p.getStudentName(), p.getStudentEmail(), p.getLectId(),
				p.getLecturerName(), p.getProgrammeId(), p.getModuleId(), p.getModuleName(), p.getCrn(),
				p.getReason(), p.getDecisionLecturerId(), p.getDecisionLecturerName(), p.getRejectionReason(),
				instant(p.getSubmittedAt()), instant(p.getDocumentReceivedAt()), instant(p.getDecisionAt()),
				instant(p.getWithdrawnAt()), instant(p.getArchivedAt()), p.isArchived());
	}

	/** API status codes; the database keeps the legacy values False / True / Rejected / Withdrawn. */
	static String statusCode(Postponement p) {
		if (p.isApproved()) {
			return "APPROVED";
		}
		if (p.isRejected()) {
			return "REJECTED";
		}
		if (p.isWithdrawn()) {
			return "WITHDRAWN";
		}
		return "PENDING";
	}

	static Instant instant(Date date) {
		return date == null ? null : Instant.ofEpochMilli(date.getTime());
	}
}
