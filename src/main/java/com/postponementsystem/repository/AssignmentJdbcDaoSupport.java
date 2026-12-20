package com.postponementsystem.repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.support.JdbcDaoSupport;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.ModuleAssignment;
import com.postponementsystem.domain.ProgrammeAssignment;

@Repository
public class AssignmentJdbcDaoSupport extends JdbcDaoSupport implements AssignmentDAO {

	private static final String YEAR_RECORD_SELECT = "select p.Programme_ID, p.Coord_ID, l.Firstname, l.Surname "
			+ "from programme p left join lecturer l on l.Lect_ID = p.Coord_ID "
			+ "where p.Archived_At is null order by p.Programme_ID";

	private static final String MODULE_SELECT = "select m.Module_ID, m.CRN, m.Name, m.Lect_ID, "
			+ "sem.Programme_ID, l.Firstname, l.Surname from modules m "
			+ "left join semester sem on sem.Semester_ID = m.Semester_ID "
			+ "left join lecturer l on l.Lect_ID = m.Lect_ID where m.Archived_At is null ";

	@Autowired
	AssignmentJdbcDaoSupport(DataSource dataSource) {
		setDataSource(dataSource);
	}

	private static String name(String first, String last) {
		if (first == null && last == null) {
			return null;
		}
		return ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
	}

	private static final RowMapper<ModuleAssignment> MODULE_MAPPER = (rs, rowNumber) -> {
		ModuleAssignment assignment = new ModuleAssignment();
		assignment.setModuleId(rs.getString("Module_ID"));
		assignment.setCrnNumber(rs.getInt("CRN"));
		assignment.setModuleName(rs.getString("Name"));
		assignment.setYearProgrammeId(rs.getString("Programme_ID"));
		assignment.setProgrammeId(ProgrammeAssignment.programmeOf(rs.getString("Programme_ID")));
		assignment.setLecturerId(rs.getString("Lect_ID"));
		assignment.setLecturerName(name(rs.getString("Firstname"), rs.getString("Surname")));
		return assignment;
	};

	/** Groups the programme year records by programme code. */
	private Map<String, ProgrammeAssignment> programmes() {
		final Map<String, ProgrammeAssignment> byProgramme = new LinkedHashMap<String, ProgrammeAssignment>();
		final Map<String, String> firstNames = new LinkedHashMap<String, String>();
		getJdbcTemplate().query(YEAR_RECORD_SELECT, rs -> {
			String programme = ProgrammeAssignment.programmeOf(rs.getString("Programme_ID"));
			String coordinator = rs.getString("Coord_ID");
			ProgrammeAssignment assignment = byProgramme.get(programme);
			if (assignment == null) {
				assignment = new ProgrammeAssignment();
				assignment.setProgrammeId(programme);
				assignment.setCoordinatorId(coordinator);
				assignment.setCoordinatorName(name(rs.getString("Firstname"), rs.getString("Surname")));
				assignment.setYearCount(1);
				byProgramme.put(programme, assignment);
				firstNames.put(programme, coordinator);
			} else {
				assignment.setYearCount(assignment.getYearCount() + 1);
				String first = firstNames.get(programme);
				if (first == null ? coordinator != null : !first.equals(coordinator)) {
					assignment.setMixed(true);
					assignment.setCoordinatorName("Different coordinators per year");
				}
			}
		});
		return byProgramme;
	}

	private List<String> yearRecords(String programme) {
		List<String> ids = new ArrayList<String>();
		for (String id : getJdbcTemplate().queryForList(
				"select Programme_ID from programme where Archived_At is null", String.class)) {
			if (ProgrammeAssignment.programmeOf(id).equals(programme)) {
				ids.add(id);
			}
		}
		return ids;
	}

	@Override
	public List<ProgrammeAssignment> listProgrammeAssignments() {
		return new ArrayList<ProgrammeAssignment>(programmes().values());
	}

	@Override
	public ProgrammeAssignment getProgrammeAssignment(String programmeId) {
		return programmes().get(programmeId);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int setProgrammeCoordinator(String programmeId, String lecturerId) {
		int updated = 0;
		for (String yearRecord : yearRecords(programmeId)) {
			updated += getJdbcTemplate().update("update programme set Coord_ID = ? where Programme_ID = ?",
					lecturerId, yearRecord);
		}
		return updated;
	}

	@Override
	public List<ModuleAssignment> listModuleAssignments(String programmeId) {
		List<ModuleAssignment> all = getJdbcTemplate().query(
				MODULE_SELECT + "order by sem.Programme_ID, m.Name, m.CRN", MODULE_MAPPER);
		if (programmeId == null || programmeId.trim().isEmpty()) {
			return all;
		}
		List<ModuleAssignment> filtered = new ArrayList<ModuleAssignment>();
		for (ModuleAssignment assignment : all) {
			if (programmeId.equals(assignment.getProgrammeId())) {
				filtered.add(assignment);
			}
		}
		return filtered;
	}

	@Override
	public ModuleAssignment getModuleAssignment(int crnNumber) {
		List<ModuleAssignment> found = getJdbcTemplate().query(MODULE_SELECT + "and m.CRN = ?",
				MODULE_MAPPER, crnNumber);
		return found.isEmpty() ? null : found.get(0);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int setModuleLecturer(int crnNumber, String lecturerId) {
		return getJdbcTemplate().update("update modules set Lect_ID = ? where CRN = ?", lecturerId, crnNumber);
	}
}
