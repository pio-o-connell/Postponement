package com.postponementsystem.repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.support.JdbcDaoSupport;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.PostponementHistory;
import com.postponementsystem.domain.Module;
import com.postponementsystem.domain.Programme;
import com.postponementsystem.domain.ProgrammeApplication;
import com.postponementsystem.domain.mappers.PostponementDetailMapper;
import com.postponementsystem.domain.mappers.PostponementMapper;
import com.postponementsystem.domain.mappers.ModuleMapper;
import com.postponementsystem.domain.mappers.ProgrammeMapper;
import com.postponementsystem.exceptions.AssignmentMissingException;

@Repository
public class PostponementJdbcDaoSupport extends JdbcDaoSupport implements
		PostponementDAO {

	private static final String DETAIL_SELECT = "SELECT d.*, "
			+ "s.Firstname AS S_First, s.Surname AS S_Last, s.Student_Email AS S_Email, "
			+ "l.Firstname AS L_First, l.Surname AS L_Last, "
			+ "dl.Firstname AS DL_First, dl.Surname AS DL_Last, "
			+ "(SELECT MIN(m.Name) FROM modules m WHERE m.Module_ID = d.Module_ID) AS Module_Name "
			+ "FROM postponements d "
			+ "LEFT JOIN student s ON s.Student_ID = d.Student_ID "
			+ "LEFT JOIN lecturer l ON l.Lect_ID = d.Lect_ID "
			+ "LEFT JOIN lecturer dl ON dl.Lect_ID = d.Decision_Lect_ID ";

	@Autowired
	PostponementJdbcDaoSupport(DataSource dataSource) {
		setDataSource(dataSource);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void createModulePostponement(String studentId, String moduleId,
			int crnNumber) {
		createModulePostponementGetId(studentId, moduleId, crnNumber);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void createProgrammePostponement(final String studentId, final String programmeId) {
		createProgrammePostponementGetId(studentId, programmeId);
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Postponement> listPostponements() {
		String SQL = "select * from postponements";
		List<Postponement> postponementList = getJdbcTemplate().query(SQL,new PostponementMapper());
		return postponementList;
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Postponement> listPostponementsByStudent(String studentID) {
		String SQL = "select * from postponements where Student_ID = ?";
		List<Postponement> postponementsList = getJdbcTemplate().query(SQL,  new Object[]{studentID}, new PostponementMapper());
		return postponementsList;
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int approveModulePostponement(String studId, String moduleId) {
		String SQL = "UPDATE postponements SET Approved='True'"
				+ " WHERE Student_ID=? AND Module_ID=? AND Approved='False'";
		return getJdbcTemplate().update(SQL, new Object[] { studId, moduleId });
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int approveProgrammePostponement(String studId, String programmeId) {

		// Update approval
		String SQL = "UPDATE postponements SET Approved='True'"
				+ " WHERE Student_ID=? AND Programme_ID=? AND Approved='False'";
		int updated = getJdbcTemplate().update(SQL, new Object[] { studId, programmeId });

		/*
		 * Delete the modules corresponding to the student and programme from
		 * the registration table
		 */
		String SQL2 = "DELETE FROM registration"
				+ " WHERE Student_ID=? AND Programme_ID=?";
		if (updated > 0) {
			getJdbcTemplate().update(SQL2, new Object[] { studId, programmeId });
		}

		return updated;

	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int countRows() {
		String SQL = "select count(*) from postponements";
		int rows = getJdbcTemplate().queryForObject(SQL, Integer.class);
		return rows;
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int createPostponementGetId(String studentID, String lectID,
			String progID, String moduleID) {
		return insertPostponement(studentID, lectID, progID, moduleID, 0, null, null);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void deletePostponementById(int id) {
		String SQL = "delete from postponements where Pos_ID = ?";
		getJdbcTemplate().update(SQL, new Object[]{id});
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void deletePostponementsByStudentID(String studentId){
		String SQL = "delete from postponements where Student_ID = ?";
		getJdbcTemplate().update(SQL, new Object[]{studentId});
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void deletePostponementsByModuleID(String moduleId){
		String SQL = "delete from postponements where Module_ID = ?";
		getJdbcTemplate().update(SQL, new Object[]{moduleId});
	}

	@Override
	@Transactional(readOnly = true, propagation = Propagation.REQUIRED)
	public Postponement getPostponement(int id) {
		String SQL = "select * from postponements where Pos_ID = ?";
		Postponement postponement = (Postponement) getJdbcTemplate().queryForObject(SQL, new Object[]{id}, new PostponementMapper());
		return postponement;
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Postponement> listPostponementsByProgramme(String programmeID) {
		String SQL = "select * from postponements where Programme_ID = ?";
		List<Postponement> postponementsList = getJdbcTemplate().query(SQL,  new Object[]{programmeID}, new PostponementMapper());
		return postponementsList;
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Postponement> listPostponementsByModule(String moduleID) {
		String SQL = "select * from postponements where Module_ID = ?";
		List<Postponement> postponementsList = getJdbcTemplate().query(SQL,  new Object[]{moduleID}, new PostponementMapper());
		return postponementsList;
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Postponement> listUnapprovedPostponements(String unapproved) {
		String SQL = "select * from postponements where Approved = ?";
		List<Postponement> postponementsList = getJdbcTemplate().query(SQL,  new Object[]{unapproved}, new PostponementMapper());
		return postponementsList;
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Postponement> listUnapprovedPostponementsByProgramme(String unapproved, String programmeID) {
		String SQL = "select * from postponements where Approved = ? and Programme_ID = ?";
		List<Postponement> postponementsList = getJdbcTemplate().query(SQL,  new Object[]{unapproved, programmeID}, new PostponementMapper());
		return postponementsList;
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Postponement> listUnapprovedPostponementsByProgrammeCoordinatorName(
			String unapproved, String firstname) {
		String SQL = "select postponements.* from postponements "
				+ "join lecturer on lecturer.Lect_ID=postponements.Lect_ID "
				+ "where postponements.Approved = ? "
				+ "and lecturer.Firstname=?";
		List<Postponement> postponementsList = getJdbcTemplate().query(SQL,  new Object[]{unapproved, firstname}, new PostponementMapper());
		return postponementsList;
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Postponement> listApprovedPostponementsByStudent(String approved, String studentID){
		String SQL = "select * from postponements where Approved = ? and Student_ID = ?";
		List<Postponement> postponementsList = getJdbcTemplate().query(SQL,  new Object[]{approved, studentID}, new PostponementMapper());
		return postponementsList;
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void updatePostponement(int id, String approval) {
		String SQL = "update postponements set Approved= ? where Pos_ID = ?";
		getJdbcTemplate().update(SQL,  new Object[] {approval, id});
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int updatePostponementStatusIfPending(int id, String approval, String lectId, String rejectionReason) {
		String SQL = "update postponements set Approved=?, Decision_Lect_ID=?, Rejection_Reason=?, Decision_At=? "
				+ "where Pos_ID=? and Approved='False' and Archived_At is null";
		return getJdbcTemplate().update(SQL, new Object[] {approval, lectId, rejectionReason, now(), id});
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int createModulePostponementGetId(String studentId, String moduleId,
			int crnNumber) {
		return createModulePostponementGetId(studentId, moduleId, crnNumber, null, null);
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int createModulePostponementGetId(String studentId, String moduleId,
			int crnNumber, String reason, Integer groupId) {

		/* CRNs are unique, so the module can be identified by CRN alone. */
		if (moduleId == null || moduleId.trim().isEmpty()) {
			List<String> moduleIds = getJdbcTemplate().queryForList(
					"SELECT Module_ID FROM modules WHERE CRN = ?", String.class, crnNumber);
			if (moduleIds.isEmpty()) {
				throw new IllegalArgumentException("The selected module does not exist.");
			}
			moduleId = moduleIds.get(0);
		}
		/* The module must be registered to the student; this also identifies the student's programme. */
		String SQL2 = "SELECT programme.* from programme"
				+ " JOIN registration on registration.Programme_ID=programme.Programme_ID"
				+ " JOIN modules on modules.CRN=registration.CRN"
				+ " AND registration.Student_ID= ?"
				+ " AND registration.CRN= ? AND modules.Module_ID= ?";
		List<Programme> programmeList = getJdbcTemplate().query(SQL2,
				new Object[] { studentId, crnNumber, moduleId }, new ProgrammeMapper());
		if (programmeList.isEmpty()) {
			throw new IllegalArgumentException("The selected module is not registered to this student.");
		}
		String programmeId = programmeList.get(0).getProgrammeId();

		/* The application is routed to the lecturer currently assigned to the module. */
		List<String> lecturers = getJdbcTemplate().queryForList(
				"SELECT Lect_ID FROM modules WHERE Module_ID = ? AND CRN = ?", String.class, moduleId, crnNumber);
		String lecturerId = lecturers.isEmpty() ? null : lecturers.get(0);
		if (lecturerId == null || lecturerId.trim().isEmpty()) {
			throw new AssignmentMissingException("No lecturer is assigned to module " + moduleId
					+ ". An administrator must configure the module assignment before a postponement can be submitted.");
		}

		return insertPostponement(studentId, lecturerId, programmeId, moduleId, crnNumber, reason, groupId);
	}

	private int insertPostponement(final String studentId, final String lecturerId, final String programmeId,
			final String moduleId, final int crnNumber, final String reason, final Integer groupId) {
		final String sql = "insert into postponements (Student_ID, Lect_ID, Programme_ID, Module_ID, CRN, Reason, "
				+ "Application_Type, Group_ID, Submitted_At) values (?, ?, ?, ?, ?, ?, ?, ?, ?)";
		KeyHolder holder = new GeneratedKeyHolder();
		getJdbcTemplate().update(con -> {
			PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
			ps.setString(1, studentId);
			ps.setString(2, lecturerId);
			ps.setString(3, programmeId);
			ps.setString(4, moduleId);
			if (crnNumber > 0) {
				ps.setInt(5, crnNumber);
			} else {
				ps.setNull(5, java.sql.Types.INTEGER);
			}
			ps.setString(6, reason);
			ps.setString(7, groupId == null ? "MODULE" : "PROGRAMME");
			if (groupId == null) {
				ps.setNull(8, java.sql.Types.INTEGER);
			} else {
				ps.setInt(8, groupId.intValue());
			}
			ps.setTimestamp(9, now());
			return ps;
		}, holder);
		return generatedPostponementId(holder);
	}

	private int generatedPostponementId(KeyHolder holder) {
		return generatedId(holder, "pos_id");
	}

	private int generatedId(KeyHolder holder, String keyName) {
		Map<String, Object> keys = holder.getKeys();
		Object id = null;
		if (keys != null) {
			for (Map.Entry<String, Object> key : keys.entrySet()) {
				if (keyName.equalsIgnoreCase(key.getKey())) {
					id = key.getValue();
					break;
				}
			}
			if (id == null && keys.size() == 1) {
				id = keys.values().iterator().next();
			}
		}
		if (!(id instanceof Number)) {
			throw new IllegalStateException("Insert did not return a numeric generated ID");
		}
		return Integer.parseInt(id.toString());
	}

	private Timestamp now() {
		return new Timestamp(System.currentTimeMillis());
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public ArrayList<Integer> createProgrammePostponementGetId(final String studentId, final String programmeId) {
		return createProgrammePostponementGetId(studentId, programmeId, null);
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public ArrayList<Integer> createProgrammePostponementGetId(final String studentId, final String programmeId,
			final String reason) {

		/* All modules registered to the student for this programme. */
		String SQL = "SELECT modules.* from modules"
				+ " JOIN registration on registration.CRN=modules.CRN"
				+ " AND registration.Student_ID=?"
				+ " AND registration.Programme_ID=?"
				+ " AND modules.Archived_At is null";
		final List<Module> studentModules = getJdbcTemplate().query(SQL,
				new Object[] { studentId, programmeId }, new ModuleMapper());
		if (studentModules.isEmpty()) {
			throw new IllegalArgumentException("No modules are registered for this student and programme.");
		}

		/* The programme coordinator and every module lecturer must be assigned before anything is created. */
		List<Programme> programmes = getJdbcTemplate().query(
				"SELECT * from programme WHERE Programme_ID=?", new Object[] { programmeId }, new ProgrammeMapper());
		if (programmes.isEmpty()) {
			throw new IllegalArgumentException("The programme does not exist.");
		}
		final String coordinatorId = programmes.get(0).getCoordinatorId();
		if (coordinatorId == null || coordinatorId.trim().isEmpty()) {
			throw new AssignmentMissingException("No programme coordinator is assigned to " + programmeId
					+ ". An administrator must configure the programme assignment before a postponement can be submitted.");
		}
		for (Module module : studentModules) {
			if (module.getLectId() == null || module.getLectId().trim().isEmpty()) {
				throw new AssignmentMissingException("No lecturer is assigned to module " + module.getName()
						+ ". An administrator must configure the module assignment before a postponement can be submitted.");
			}
		}

		final String insertGroup = "insert into programme_application "
				+ "(Student_ID, Programme_ID, Coordinator_ID, Reason, Submitted_At) values (?, ?, ?, ?, ?)";
		KeyHolder holder = new GeneratedKeyHolder();
		getJdbcTemplate().update(con -> {
			PreparedStatement ps = con.prepareStatement(insertGroup, Statement.RETURN_GENERATED_KEYS);
			ps.setString(1, studentId);
			ps.setString(2, programmeId);
			ps.setString(3, coordinatorId);
			ps.setString(4, reason);
			ps.setTimestamp(5, now());
			return ps;
		}, holder);
		Integer groupId = Integer.valueOf(generatedId(holder, "group_id"));

		ArrayList<Integer> idList = new ArrayList<Integer>();
		for (Module module : studentModules) {
			idList.add(createModulePostponementGetId(studentId, module.getModuleId(), module.getCrnNumber(),
					reason, groupId));
		}
		return idList;
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void markDocumentReceived(List<Integer> postponementIds, Integer groupId) {
		Timestamp received = now();
		for (Integer id : postponementIds) {
			getJdbcTemplate().update("update postponements set Document_Received_At=? where Pos_ID=?", received, id);
		}
		if (groupId != null) {
			getJdbcTemplate().update("update programme_application set Document_Received_At=? where Group_ID=?",
					received, groupId);
		}
	}

	@Override
	public void setDriveFileId(int postponementId, String fileId) {
		int updated = getJdbcTemplate().update("update postponements set Drive_File_ID=? where Pos_ID=?", fileId, postponementId);
		if (updated != 1) {
			throw new IllegalStateException("Could not save the document reference for postponement " + postponementId);
		}
	}

	@Override
	public String getDriveFileId(int postponementId) {
		return getJdbcTemplate().queryForObject(
				"select Drive_File_ID from postponements where Pos_ID=?", String.class, postponementId);
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Postponement> listPostponementsByCoordinatorId(String coordinatorId) {
		String SQL = "select * from postponements where Lect_ID = ?";
		List<Postponement> postponementsList = getJdbcTemplate().query(SQL,  new Object[]{coordinatorId}, new PostponementMapper());
		return postponementsList;
		}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Postponement> listUnapprovedPostponementsByCoordinatorId(String coordinatorId) {
		String SQL = "select * from postponements where Approved = 'False'and Lect_ID = ?";
		List<Postponement> postponementsList = getJdbcTemplate().query(SQL,  new Object[]{coordinatorId}, new PostponementMapper());
		return postponementsList;
	}

	@Override
	public int countActiveModulePostponements(String studentId) {
		return getJdbcTemplate().queryForObject(
				"select count(*) from postponements where Student_ID=? and Application_Type='MODULE' "
						+ "and Approved in ('False', 'True') and Archived_At is null",
				Integer.class, studentId);
	}

	@Override
	public int countActiveProgrammeApplications(String studentId) {
		return getJdbcTemplate().queryForObject(
				"select count(*) from programme_application pa where pa.Student_ID=? and exists "
						+ "(select 1 from postponements d where d.Group_ID=pa.Group_ID "
						+ "and d.Approved in ('False', 'True') and d.Archived_At is null)",
				Integer.class, studentId);
	}

	@SuppressWarnings("unchecked")
	private List<Postponement> detailQuery(String where, Object... args) {
		return getJdbcTemplate().query(DETAIL_SELECT + where + " order by d.Pos_ID", args,
				new PostponementDetailMapper());
	}

	@Override
	public Postponement getPostponementDetail(int id) {
		List<Postponement> found = detailQuery("where d.Pos_ID = ?", id);
		return found.isEmpty() ? null : found.get(0);
	}

	@Override
	public List<Postponement> listPostponementDetails(boolean includeArchived) {
		return includeArchived ? detailQuery("") : detailQuery("where d.Archived_At is null");
	}

	@Override
	public List<Postponement> listPostponementDetailsByStudent(String studentId) {
		return detailQuery("where d.Student_ID = ? and d.Archived_At is null", studentId);
	}

	@Override
	public List<Postponement> listPendingPostponementDetailsByLecturer(String lecturerId) {
		return detailQuery("where d.Lect_ID = ? and d.Approved = 'False' and d.Archived_At is null", lecturerId);
	}

	@Override
	public List<Postponement> listProcessedPostponementDetailsByLecturer(String lecturerId) {
		return detailQuery("where (d.Lect_ID = ? or d.Decision_Lect_ID = ?) "
				+ "and d.Approved in ('True', 'Rejected') and d.Archived_At is null", lecturerId, lecturerId);
	}

	@Override
	public List<Postponement> listPostponementDetailsByGroup(int groupId) {
		return detailQuery("where d.Group_ID = ? and d.Archived_At is null", groupId);
	}

	private static final String APPLICATION_SELECT = "select pa.*, s.Firstname as S_First, s.Surname as S_Last, "
			+ "c.Firstname as C_First, c.Surname as C_Last from programme_application pa "
			+ "left join student s on s.Student_ID = pa.Student_ID "
			+ "left join lecturer c on c.Lect_ID = pa.Coordinator_ID ";

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private List<ProgrammeApplication> applicationQuery(String where, Object... args) {
		RowMapper mapper = (rs, rowNumber) -> {
			ProgrammeApplication application = new ProgrammeApplication();
			application.setGroupId(rs.getInt("Group_ID"));
			application.setStudentId(rs.getString("Student_ID"));
			application.setStudentName(join(rs.getString("S_First"), rs.getString("S_Last")));
			application.setProgrammeId(rs.getString("Programme_ID"));
			application.setCoordinatorId(rs.getString("Coordinator_ID"));
			application.setCoordinatorName(join(rs.getString("C_First"), rs.getString("C_Last")));
			application.setReason(rs.getString("Reason"));
			Timestamp submitted = rs.getTimestamp("Submitted_At");
			application.setSubmittedAt(submitted == null ? null : new Date(submitted.getTime()));
			Timestamp received = rs.getTimestamp("Document_Received_At");
			application.setDocumentReceivedAt(received == null ? null : new Date(received.getTime()));
			return application;
		};
		List<ProgrammeApplication> applications = getJdbcTemplate()
				.query(APPLICATION_SELECT + where + " order by pa.Group_ID", args, mapper);
		for (ProgrammeApplication application : applications) {
			application.setModules(listPostponementDetailsByGroup(application.getGroupId()));
		}
		return applications;
	}

	private static String join(String first, String last) {
		if (first == null && last == null) {
			return null;
		}
		return ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
	}

	@Override
	public ProgrammeApplication getProgrammeApplication(int groupId) {
		List<ProgrammeApplication> found = applicationQuery("where pa.Group_ID = ?", groupId);
		return found.isEmpty() ? null : found.get(0);
	}

	@Override
	public List<ProgrammeApplication> listProgrammeApplicationsByStudent(String studentId) {
		return applicationQuery("where pa.Student_ID = ?", studentId);
	}

	@Override
	public List<ProgrammeApplication> listProgrammeApplicationsByCoordinator(String coordinatorId) {
		return applicationQuery("where pa.Coordinator_ID = ?", coordinatorId);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int withdrawIfPending(int id, String studentId) {
		return getJdbcTemplate().update("update postponements set Approved='Withdrawn', Withdrawn_At=? "
				+ "where Pos_ID=? and Student_ID=? and Approved='False' and Archived_At is null",
				now(), id, studentId);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int reassignPostponement(int id, String newLecturerId) {
		return getJdbcTemplate().update("update postponements set Lect_ID=? where Pos_ID=?", newLecturerId, id);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int updatePostponementReason(int id, String reason) {
		return getJdbcTemplate().update("update postponements set Reason=? where Pos_ID=?", reason, id);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int updateDecisionDetails(int id, String approval, String decisionLecturerId, String rejectionReason) {
		boolean pending = Postponement.PENDING.equalsIgnoreCase(approval);
		return getJdbcTemplate().update("update postponements set Approved=?, Decision_Lect_ID=?, Rejection_Reason=?, "
				+ "Decision_At=? where Pos_ID=?", approval, pending ? null : decisionLecturerId,
				pending ? null : rejectionReason, pending ? null : now(), id);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int archivePostponement(int id, String archivedBy) {
		return getJdbcTemplate().update("update postponements set Archived_At=?, Archived_By=? "
				+ "where Pos_ID=? and Archived_At is null", now(), archivedBy, id);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int restorePostponement(int id) {
		return getJdbcTemplate().update("update postponements set Archived_At=null, Archived_By=null "
				+ "where Pos_ID=? and Archived_At is not null", id);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void addHistory(int posId, String eventType, String actor, String previousValue, String newValue,
			String reason) {
		getJdbcTemplate().update("insert into postponement_history "
				+ "(Pos_ID, Event_Type, Actor, Previous_Value, New_Value, Reason, Created_At) "
				+ "values (?, ?, ?, ?, ?, ?, ?)",
				posId, eventType, actor, previousValue, newValue, reason, now());
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	@Override
	public List<PostponementHistory> listHistory(int posId) {
		RowMapper mapper = (rs, rowNumber) -> {
			PostponementHistory entry = new PostponementHistory();
			entry.setHistoryId(rs.getInt("History_ID"));
			entry.setPosId(rs.getInt("Pos_ID"));
			entry.setEventType(rs.getString("Event_Type"));
			entry.setActor(rs.getString("Actor"));
			entry.setPreviousValue(rs.getString("Previous_Value"));
			entry.setNewValue(rs.getString("New_Value"));
			entry.setReason(rs.getString("Reason"));
			Timestamp created = rs.getTimestamp("Created_At");
			entry.setCreatedAt(created == null ? null : new Date(created.getTime()));
			return entry;
		};
		return getJdbcTemplate().query("select * from postponement_history where Pos_ID=? order by History_ID",
				new Object[] { posId }, mapper);
	}

	@Override
	public int countPostponementsReferencingStudent(String studentId) {
		return getJdbcTemplate().queryForObject("select count(*) from postponements where Student_ID=?",
				Integer.class, studentId);
	}

	@Override
	public int countPostponementsReferencingModule(String moduleId) {
		return getJdbcTemplate().queryForObject("select count(*) from postponements where Module_ID=?",
				Integer.class, moduleId);
	}

	@Override
	public int countPostponementsReferencingProgramme(String programmeId) {
		return getJdbcTemplate().queryForObject("select count(*) from postponements where Programme_ID=?",
				Integer.class, programmeId);
	}

	@Override
	public int countPostponementsReferencingLecturer(String lecturerId) {
		return getJdbcTemplate().queryForObject(
				"select count(*) from postponements where Lect_ID=? or Decision_Lect_ID=?",
				Integer.class, lecturerId, lecturerId);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int updateProgrammeApplicationCoordinator(int groupId, String coordinatorId) {
		return getJdbcTemplate().update("update programme_application set Coordinator_ID = ? where Group_ID = ?",
				coordinatorId, groupId);
	}

	@Override
	public List<com.postponementsystem.domain.RegistrationChoice> listRegistrationChoices() {
		return getJdbcTemplate().query("select r.Student_ID, s.Firstname, s.Surname, r.CRN, m.Name, r.Programme_ID "
				+ "from registration r join student s on s.Student_ID = r.Student_ID "
				+ "join modules m on m.CRN = r.CRN where s.Archived_At is null and m.Archived_At is null "
				+ "order by s.Surname, s.Firstname, m.Name", (rs, rowNumber) -> {
					com.postponementsystem.domain.RegistrationChoice choice = new com.postponementsystem.domain.RegistrationChoice();
					choice.setStudentId(rs.getString("Student_ID"));
					choice.setStudentName(join(rs.getString("Firstname"), rs.getString("Surname")));
					choice.setCrn(rs.getInt("CRN"));
					choice.setModuleName(rs.getString("Name"));
					choice.setProgrammeId(rs.getString("Programme_ID"));
					return choice;
				});
	}
}
