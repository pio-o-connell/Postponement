package com.postponementsystem.dto;

import java.time.Instant;
import java.util.List;

import com.postponementsystem.domain.ProgrammeApplication;

/** JSON view of a programme application and the module-level records that belong to it. */
public record ProgrammeApplicationDto(
		int groupId,
		String studentId,
		String studentName,
		String programmeId,
		String coordinatorId,
		String coordinatorName,
		String reason,
		String overallStatus,
		boolean withdrawable,
		Instant submittedAt,
		Instant documentReceivedAt,
		List<PostponementDto> modules) {

	public static ProgrammeApplicationDto from(ProgrammeApplication a) {
		return new ProgrammeApplicationDto(a.getGroupId(), a.getStudentId(), a.getStudentName(), a.getProgrammeId(),
				a.getCoordinatorId(), a.getCoordinatorName(), a.getReason(), a.getOverallStatus(), a.isWithdrawable(),
				PostponementDto.instant(a.getSubmittedAt()), PostponementDto.instant(a.getDocumentReceivedAt()),
				a.getModules().stream().map(PostponementDto::from).toList());
	}
}
