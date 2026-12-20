package com.postponementsystem.domain.mappers;

import java.sql.ResultSet;
import java.sql.SQLException;

import com.postponementsystem.domain.Postponement;

/**
 * Maps a postponement row joined with the readable names shown in the interface.
 * The query must provide the aliases S_First, S_Last, S_Email, L_First, L_Last, DL_First, DL_Last and Module_Name.
 */
public class PostponementDetailMapper extends PostponementMapper {

	@Override
	public Object mapRow(ResultSet rs, int rowNumber) throws SQLException {
		Postponement postponement = (Postponement) super.mapRow(rs, rowNumber);
		postponement.setStudentName(name(rs.getString("S_First"), rs.getString("S_Last")));
		postponement.setStudentEmail(rs.getString("S_Email"));
		postponement.setModuleName(rs.getString("Module_Name"));
		postponement.setLecturerName(name(rs.getString("L_First"), rs.getString("L_Last")));
		postponement.setDecisionLecturerName(name(rs.getString("DL_First"), rs.getString("DL_Last")));
		return postponement;
	}

	private static String name(String first, String last) {
		if (first == null && last == null) {
			return null;
		}
		return ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
	}
}
