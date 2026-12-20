package com.postponementsystem.domain.mappers;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Date;

import org.springframework.jdbc.core.RowMapper;

import com.postponementsystem.domain.Postponement;

@SuppressWarnings("rawtypes")
public class PostponementMapper implements RowMapper {

	@Override
	public Object mapRow(ResultSet rs, int rowNumber) throws SQLException {
		Postponement postponement = new Postponement();
		postponement.setPosId(rs.getInt("Pos_ID"));
		postponement.setStudentId(rs.getString("Student_ID"));
		postponement.setLectId(rs.getString("Lect_ID"));
		postponement.setProgrammeId(rs.getString("Programme_ID"));
		postponement.setModuleId(rs.getString("Module_ID"));
		postponement.setApproval(rs.getString("Approved"));
		postponement.setDecisionLecturerId(rs.getString("Decision_Lect_ID"));
		postponement.setRejectionReason(rs.getString("Rejection_Reason"));
		postponement.setApplicationType(rs.getString("Application_Type"));
		int groupId = rs.getInt("Group_ID");
		postponement.setGroupId(rs.wasNull() ? null : Integer.valueOf(groupId));
		postponement.setCrn(rs.getInt("CRN"));
		postponement.setReason(rs.getString("Reason"));
		postponement.setSubmittedAt(date(rs.getTimestamp("Submitted_At")));
		postponement.setDocumentReceivedAt(date(rs.getTimestamp("Document_Received_At")));
		postponement.setDecisionAt(date(rs.getTimestamp("Decision_At")));
		postponement.setWithdrawnAt(date(rs.getTimestamp("Withdrawn_At")));
		postponement.setArchivedAt(date(rs.getTimestamp("Archived_At")));
		postponement.setArchivedBy(rs.getString("Archived_By"));
		return postponement;

	}

	static Date date(Timestamp timestamp) {
		return timestamp == null ? null : new Date(timestamp.getTime());
	}

}
