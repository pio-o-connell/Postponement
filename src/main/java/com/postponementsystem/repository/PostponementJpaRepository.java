package com.postponementsystem.repository;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.TypedQuery;
import jakarta.persistence.LockModeType;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.PostponementHistory;
import com.postponementsystem.domain.ProgrammeApplication;
import com.postponementsystem.domain.RegistrationChoice;
import com.postponementsystem.domain.Student;
import com.postponementsystem.exceptions.AssignmentMissingException;

/**
 * JPA/Hibernate implementation of the postponement persistence operations (EntityManager based).
 *
 * <p>State changes that must only apply while the application is still in a given state (decide, withdraw,
 * archive...) are single conditional JPQL updates, so two concurrent requests cannot both succeed.
 */
@Repository
@Transactional(readOnly = true)
public class PostponementJpaRepository extends AbstractJpaRepository implements PostponementDAO {

	private static final String YEAR_CODE = "concat(y.programmeId, '_Y', cast(y.yearNumber as string))";

	private static final String DETAIL_SELECT = "select d, s.firstName, s.lastName, s.email, l.firstName, l.lastName, "
			+ "dl.firstName, dl.lastName, (select min(c.moduleName) from ModuleCatalogue c where c.moduleId = d.moduleId) "
			+ "from Postponement d left join d.student s left join d.lecturer l left join d.decisionLecturer dl ";

	private static final String APPLICATION_SELECT = "select pa, s.firstName, s.lastName, c.firstName, c.lastName "
			+ "from ProgrammeApplication pa left join pa.student s left join pa.coordinator c ";

	private TypedQuery<Postponement> postponements(String where, Object... namedParameters) {
		TypedQuery<Postponement> query = em.createQuery("select p from Postponement p " + where + " order by p.posId",
				Postponement.class);
		bind(query, namedParameters);
		return query;
	}

	private static void bind(jakarta.persistence.Query query, Object... namedParameters) {
		for (int i = 0; i < namedParameters.length; i += 2) {
			query.setParameter((String) namedParameters[i], namedParameters[i + 1]);
		}
	}

	private List<Postponement> list(String where, Object... namedParameters) {
		return detached(postponements(where, namedParameters).getResultList());
	}

	@Override
	@Transactional
	public void createModulePostponement(String studentId, String moduleId, int crnNumber) {
		createModulePostponementGetId(studentId, moduleId, crnNumber);
	}

	@Override
	@Transactional
	public void createProgrammePostponement(final String studentId, final String programmeId) {
		createProgrammePostponementGetId(studentId, programmeId);
	}

	@Override
	public List<Postponement> listPostponements() {
		return list("");
	}

	@Override
	public List<Postponement> listPostponementsByStudent(String studentID) {
		return list("where p.studentId = :student", "student", studentID);
	}

	@Override
	@Transactional
	public void lockStudentForSubmission(String studentId) {
		if (em.find(Student.class, studentId, LockModeType.PESSIMISTIC_WRITE) == null) {
			throw new IllegalArgumentException("The selected student does not exist.");
		}
	}

	@Override
	public boolean hasPendingModulePostponement(String studentId, String moduleId, int crnNumber) {
		String moduleCondition = moduleId == null || moduleId.trim().isEmpty()
				? "exists (select 1 from AcademicOffering o, ProgrammeModule pm where o.crn = :crn "
						+ "and pm.programmeModuleId = o.programmeModuleId and pm.moduleId = p.moduleId)"
				: "p.moduleId = :module";
		TypedQuery<Long> query = em.createQuery("select count(p) from Postponement p "
				+ "where p.studentId = :student and p.archivedAt is null and upper(p.approval) = 'FALSE' and ("
				+ moduleCondition + " or ((p.groupId is not null or upper(p.applicationType) = 'PROGRAMME') "
				+ "and exists (select 1 from AcademicRegistration r, ProgrammeEnrollment e, AcademicOffering o, "
				+ "ProgrammeYear y where e.enrollmentId = r.enrollmentId and e.studentId = :student "
				+ "and o.offeringId = r.offeringId and o.crn = :crn and y.programmeYearId = o.programmeYearId "
				+ "and " + YEAR_CODE + " = p.programmeId)))",
				Long.class).setParameter("student", studentId).setParameter("crn", crnNumber);
		if (moduleId != null && !moduleId.trim().isEmpty()) {
			query.setParameter("module", moduleId);
		}
		return count(query) > 0;
	}

	@Override
	public boolean hasPendingProgrammePostponement(String studentId, String programmeId) {
		return count(em.createQuery("select count(p) from Postponement p where p.studentId = :student "
				+ "and p.programmeId = :programme and p.archivedAt is null and upper(p.approval) = 'FALSE'",
				Long.class).setParameter("student", studentId).setParameter("programme", programmeId)) > 0;
	}

	@Override
	public boolean isPayableApplication(String applicationType, long applicationId, String studentId) {
		String applicationCondition = "MODULE".equals(applicationType)
				? "p.posId = :id and p.groupId is null" : "p.groupId = :id";
		int id = Math.toIntExact(applicationId);
		return count(em.createQuery("select count(p) from Postponement p where " + applicationCondition
				+ " and p.studentId = :student and p.approval = 'False' and p.archivedAt is null", Long.class)
				.setParameter("id", id).setParameter("student", studentId)) > 0;
	}

	@Override
	public boolean applicationBelongsToStudent(String applicationType, long applicationId, String studentId) {
		int id = Math.toIntExact(applicationId);
		if ("MODULE".equals(applicationType)) {
			return count(em.createQuery("select count(p) from Postponement p where p.posId = :id "
					+ "and p.groupId is null and p.studentId = :student", Long.class)
					.setParameter("id", id).setParameter("student", studentId)) > 0;
		}
		if ("PROGRAMME".equals(applicationType)) {
			return count(em.createQuery("select count(p) from ProgrammeApplication p where p.groupId = :id "
					+ "and p.studentId = :student", Long.class)
					.setParameter("id", id).setParameter("student", studentId)) > 0;
		}
		return false;
	}

	@Override
	@Transactional
	public int approveModulePostponement(String studId, String moduleId) {
		return execute(em.createQuery("update Postponement p set p.approval = 'True', p.version = p.version + 1 "
				+ "where p.studentId = :student and p.moduleId = :module and p.approval = 'False'")
				.setParameter("student", studId).setParameter("module", moduleId));
	}

	@Override
	@Transactional
	public int approveProgrammePostponement(String studId, String programmeId) {
		int updated = execute(em.createQuery("update Postponement p set p.approval = 'True', p.version = p.version + 1 "
				+ "where p.studentId = :student and p.programmeId = :programme and p.approval = 'False'")
				.setParameter("student", studId).setParameter("programme", programmeId));
		// The student's registrations for the programme are removed once it is approved.
		if (updated > 0) {
			execute(em.createQuery("delete from AcademicRegistration r where r.enrollmentId in "
					+ "(select e.enrollmentId from ProgrammeEnrollment e where e.studentId = :student) "
					+ "and r.offeringId in (select o.offeringId from AcademicOffering o, ProgrammeYear y "
					+ "where y.programmeYearId = o.programmeYearId and " + YEAR_CODE + " = :programme)")
					.setParameter("student", studId).setParameter("programme", programmeId));
		}
		return updated;
	}

	@Override
	public int countRows() {
		return count(em.createQuery("select count(p) from Postponement p", Long.class));
	}

	@Override
	@Transactional
	public int createPostponementGetId(String studentID, String lectID, String progID, String moduleID) {
		return insertPostponement(studentID, lectID, progID, moduleID, 0, null, null);
	}

	@Override
	@Transactional
	public void deletePostponementById(int id) {
		execute(em.createQuery("delete from Postponement p where p.posId = :id").setParameter("id", id));
	}

	@Override
	@Transactional
	public void deletePostponementsByStudentID(String studentId) {
		execute(em.createQuery("delete from Postponement p where p.studentId = :student")
				.setParameter("student", studentId));
	}

	@Override
	@Transactional
	public void deletePostponementsByModuleID(String moduleId) {
		execute(em.createQuery("delete from Postponement p where p.moduleId = :module")
				.setParameter("module", moduleId));
	}

	@Override
	@Transactional(noRollbackFor = EmptyResultDataAccessException.class)
	public Postponement getPostponement(int id) {
		Postponement postponement = em.find(Postponement.class, id);
		if (postponement == null) {
			throw new EmptyResultDataAccessException(1);
		}
		return detached(postponement);
	}

	@Override
	public List<Postponement> listPostponementsByProgramme(String programmeID) {
		return list("where p.programmeId = :programme", "programme", programmeID);
	}

	@Override
	public List<Postponement> listPostponementsByModule(String moduleID) {
		return list("where p.moduleId = :module", "module", moduleID);
	}

	@Override
	public List<Postponement> listUnapprovedPostponements(String unapproved) {
		return list("where p.approval = :approval", "approval", unapproved);
	}

	@Override
	public List<Postponement> listUnapprovedPostponementsByProgramme(String unapproved, String programmeID) {
		return list("where p.approval = :approval and p.programmeId = :programme", "approval", unapproved,
				"programme", programmeID);
	}

	@Override
	public List<Postponement> listUnapprovedPostponementsByProgrammeCoordinatorName(String unapproved,
			String firstname) {
		return detached(em.createQuery("select p from Postponement p join p.lecturer l "
				+ "where p.approval = :approval and l.firstName = :first order by p.posId", Postponement.class)
				.setParameter("approval", unapproved).setParameter("first", firstname).getResultList());
	}

	@Override
	public List<Postponement> listApprovedPostponementsByStudent(String approved, String studentID) {
		return list("where p.approval = :approval and p.studentId = :student", "approval", approved, "student",
				studentID);
	}

	@Override
	@Transactional
	public void updatePostponement(int id, String approval) {
		execute(em.createQuery("update Postponement p set p.approval = :approval, p.version = p.version + 1 "
				+ "where p.posId = :id")
				.setParameter("approval", approval).setParameter("id", id));
	}

	@Override
	@Transactional
	public int updatePostponementStatusIfPending(int id, String approval, String lectId, String rejectionReason,
			boolean administrator) {
		return execute(em.createQuery("update Postponement p set p.approval = :approval, "
				+ "p.decisionLecturerId = :lecturer, p.rejectionReason = :reason, p.decisionAt = :at, "
				+ "p.version = p.version + 1 "
				+ "where p.posId = :id and p.approval = 'False' and p.archivedAt is null "
				+ "and (:administrator = true or p.lectId = :lecturer)")
				.setParameter("approval", approval).setParameter("lecturer", lectId)
				.setParameter("reason", rejectionReason).setParameter("at", now()).setParameter("id", id)
				.setParameter("administrator", administrator));
	}

	@Override
	@Transactional
	public int createModulePostponementGetId(String studentId, String moduleId, int crnNumber) {
		return createModulePostponementGetId(studentId, moduleId, crnNumber, null, null);
	}

	@Override
	@Transactional
	public int createModulePostponementGetId(String studentId, String moduleId, int crnNumber, String reason,
			Integer groupId) {

		/* CRNs are unique, so the module can be identified by CRN alone. */
		if (moduleId == null || moduleId.trim().isEmpty()) {
			List<String> moduleIds = em.createQuery("select pm.moduleId from AcademicOffering o, ProgrammeModule pm "
					+ "where pm.programmeModuleId = o.programmeModuleId and o.crn = :crn",
					String.class).setParameter("crn", crnNumber).getResultList();
			if (moduleIds.isEmpty()) {
				throw new IllegalArgumentException("The selected module does not exist.");
			}
			moduleId = moduleIds.get(0);
		}
		/* The module must be registered to the student; this also identifies the student's programme year. */
		List<String> programmes = em.createQuery("select " + YEAR_CODE + " from AcademicRegistration r, "
				+ "ProgrammeEnrollment e, AcademicOffering o, ProgrammeModule pm, ProgrammeYear y, AcademicProgramme ap "
				+ "where e.enrollmentId = r.enrollmentId and e.studentId = :student and o.offeringId = r.offeringId "
				+ "and o.crn = :crn and o.archivedAt is null "
				+ "and pm.programmeModuleId = o.programmeModuleId and pm.moduleId = :module "
				+ "and y.programmeYearId = o.programmeYearId and ap.programmeId = y.programmeId "
				+ "and ap.archivedAt is null", String.class)
				.setParameter("student", studentId).setParameter("crn", crnNumber).setParameter("module", moduleId)
				.getResultList();
		if (programmes.isEmpty()) {
			throw new IllegalArgumentException("The selected module is not registered to this student.");
		}
		String programmeId = programmes.get(0);

		/* The application is routed to the lecturer currently assigned to the module. */
		List<String> lecturers = em.createQuery("select o.lecturerId from AcademicOffering o, ProgrammeModule pm "
				+ "where pm.programmeModuleId = o.programmeModuleId and pm.moduleId = :module and o.crn = :crn",
				String.class).setParameter("module", moduleId).setParameter("crn", crnNumber).getResultList();
		String lecturerId = lecturers.isEmpty() ? null : lecturers.get(0);
		if (lecturerId == null || lecturerId.trim().isEmpty()) {
			throw new AssignmentMissingException("No lecturer is assigned to module " + moduleId
					+ ". An administrator must configure the module assignment before a postponement can be submitted.");
		}

		return insertPostponement(studentId, lecturerId, programmeId, moduleId, crnNumber, reason, groupId);
	}

	private int insertPostponement(String studentId, String lecturerId, String programmeId, String moduleId,
			int crnNumber, String reason, Integer groupId) {
		Postponement postponement = new Postponement();
		postponement.setStudentId(studentId);
		postponement.setLectId(lecturerId);
		postponement.setProgrammeId(programmeId);
		postponement.setModuleId(moduleId);
		postponement.setCrn(crnNumber);
		postponement.setReason(reason);
		postponement.setApplicationType(groupId == null ? "MODULE" : "PROGRAMME");
		postponement.setGroupId(groupId);
		postponement.setSubmittedAt(now());
		em.persist(postponement);
		em.flush();
		int id = postponement.getPosId();
		em.detach(postponement);
		return id;
	}

	@Override
	@Transactional
	public ArrayList<Integer> createProgrammePostponementGetId(final String studentId, final String programmeId) {
		return createProgrammePostponementGetId(studentId, programmeId, null);
	}

	@Override
	@Transactional
	public ArrayList<Integer> createProgrammePostponementGetId(final String studentId, final String programmeId,
			final String reason) {

		/* All active modules registered to the student for this programme year. */
		List<Object[]> studentModules = em.createQuery("select o.crn, pm.moduleId, c.moduleName, o.lecturerId "
				+ "from AcademicRegistration r, ProgrammeEnrollment e, AcademicOffering o, ProgrammeModule pm, "
				+ "ModuleCatalogue c, ProgrammeYear y, AcademicProgramme ap where e.enrollmentId = r.enrollmentId "
				+ "and e.studentId = :student and o.offeringId = r.offeringId "
				+ "and pm.programmeModuleId = o.programmeModuleId and c.moduleId = pm.moduleId "
				+ "and y.programmeYearId = o.programmeYearId and ap.programmeId = y.programmeId "
				+ "and ap.archivedAt is null and " + YEAR_CODE + " = :programme "
				+ "and o.archivedAt is null order by o.crn", Object[].class)
				.setParameter("student", studentId).setParameter("programme", programmeId).getResultList();
		if (studentModules.isEmpty()) {
			throw new IllegalArgumentException("No modules are registered for this student and programme.");
		}

		/* The programme coordinator and every module lecturer must be assigned before anything is created. */
		List<String> coordinators = em.createQuery("select p.coordinatorId from AcademicProgramme p, ProgrammeYear y "
				+ "where p.programmeId = y.programmeId and " + YEAR_CODE + " = :programme", String.class)
				.setParameter("programme", programmeId).getResultList();
		if (coordinators.isEmpty()) {
			throw new IllegalArgumentException("The programme does not exist.");
		}
		String coordinatorId = coordinators.get(0);
		if (coordinatorId == null || coordinatorId.trim().isEmpty()) {
			throw new AssignmentMissingException("No programme coordinator is assigned to " + programmeId
					+ ". An administrator must configure the programme assignment before a postponement can be submitted.");
		}
		for (Object[] module : studentModules) {
			String lecturer = (String) module[3];
			if (lecturer == null || lecturer.trim().isEmpty()) {
				throw new AssignmentMissingException("No lecturer is assigned to module " + module[2]
						+ ". An administrator must configure the module assignment before a postponement can be submitted.");
			}
		}

		ProgrammeApplication application = new ProgrammeApplication();
		application.setStudentId(studentId);
		application.setProgrammeId(programmeId);
		application.setCoordinatorId(coordinatorId);
		application.setReason(reason);
		application.setSubmittedAt(now());
		em.persist(application);
		em.flush();
		Integer groupId = Integer.valueOf(application.getGroupId());
		em.detach(application);

		ArrayList<Integer> idList = new ArrayList<Integer>();
		for (Object[] module : studentModules) {
			idList.add(createModulePostponementGetId(studentId, (String) module[1], (Integer) module[0], reason,
					groupId));
		}
		return idList;
	}

	@Override
	@Transactional
	public void markDocumentReceived(List<Integer> postponementIds, Integer groupId) {
		Date received = now();
		for (Integer id : postponementIds) {
			execute(em.createQuery("update Postponement p set p.documentReceivedAt = :at, "
					+ "p.version = p.version + 1 where p.posId = :id")
					.setParameter("at", received).setParameter("id", id));
		}
		if (groupId != null) {
			execute(em.createQuery("update ProgrammeApplication pa set pa.documentReceivedAt = :at "
					+ "where pa.groupId = :group").setParameter("at", received).setParameter("group", groupId));
		}
	}

	@Override
	@Transactional
	public void setDriveFileId(int postponementId, String fileId) {
		int updated = execute(em.createQuery("update PostponementDocument p set p.driveFileId = :file where p.posId = :id")
				.setParameter("file", fileId).setParameter("id", postponementId));
		if (updated != 1) {
			throw new IllegalStateException("Could not save the document reference for postponement " + postponementId);
		}
	}

	@Override
	@Transactional(noRollbackFor = EmptyResultDataAccessException.class)
	public String getDriveFileId(int postponementId) {
		return one(em.createQuery("select p.driveFileId from PostponementDocument p where p.posId = :id", String.class)
				.setParameter("id", postponementId));
	}

	@Override
	public List<Postponement> listPostponementsByCoordinatorId(String coordinatorId) {
		return list("where p.lectId = :lecturer", "lecturer", coordinatorId);
	}

	@Override
	public List<Postponement> listUnapprovedPostponementsByCoordinatorId(String coordinatorId) {
		return list("where p.approval = 'False' and p.lectId = :lecturer "
				+ "and ((p.groupId is null and exists (select 1 from Payment pay "
				+ "where pay.applicationType = 'MODULE' and pay.applicationId = p.posId "
				+ "and pay.paymentStatus = 'SUCCEEDED')) "
				+ "or (p.groupId is not null and exists (select 1 from Payment pay "
				+ "where pay.applicationType = 'PROGRAMME' and pay.applicationId = p.groupId "
				+ "and pay.paymentStatus = 'SUCCEEDED')))",
				"lecturer", coordinatorId);
	}

	@Override
	public int countActiveModulePostponements(String studentId) {
		return count(em.createQuery("select count(p) from Postponement p where p.studentId = :student "
				+ "and p.applicationType = 'MODULE' and p.approval in ('False', 'True') and p.archivedAt is null",
				Long.class).setParameter("student", studentId));
	}

	@Override
	public int countActiveProgrammeApplications(String studentId) {
		return count(em.createQuery("select count(pa) from ProgrammeApplication pa where pa.studentId = :student "
				+ "and exists (select 1 from Postponement d where d.groupId = pa.groupId "
				+ "and d.approval in ('False', 'True') and d.archivedAt is null)", Long.class)
				.setParameter("student", studentId));
	}

	/** Runs a detail query: each row is the postponement followed by the readable names joined to it. */
	private List<Postponement> detailQuery(String where, Object... namedParameters) {
		TypedQuery<Object[]> query = em.createQuery(DETAIL_SELECT + where + " order by d.posId", Object[].class);
		bind(query, namedParameters);
		return mapPostponementDetails(query.getResultList());
	}

	private List<Postponement> detailPageQuery(String where, int offset, int limit, Object... namedParameters) {
		TypedQuery<Object[]> query = em.createQuery(DETAIL_SELECT + where + " order by d.posId", Object[].class);
		bind(query, namedParameters);
		return mapPostponementDetails(query.setFirstResult(offset).setMaxResults(limit).getResultList());
	}

	private List<Postponement> mapPostponementDetails(List<Object[]> rows) {
		List<Postponement> result = new ArrayList<Postponement>();
		for (Object[] row : rows) {
			Postponement postponement = (Postponement) row[0];
			em.detach(postponement);
			postponement.setStudentName(name((String) row[1], (String) row[2]));
			postponement.setStudentEmail((String) row[3]);
			postponement.setLecturerName(name((String) row[4], (String) row[5]));
			postponement.setDecisionLecturerName(name((String) row[6], (String) row[7]));
			postponement.setModuleName((String) row[8]);
			String paymentType = postponement.getGroupId() == null ? "MODULE" : "PROGRAMME";
			long applicationId = postponement.getGroupId() == null ? postponement.getPosId() : postponement.getGroupId();
			List<com.postponementsystem.domain.Payment> payments = em.createQuery(
					"select pay from Payment pay where pay.applicationType = :type "
							+ "and pay.applicationId = :id", com.postponementsystem.domain.Payment.class)
					.setParameter("type", paymentType).setParameter("id", applicationId).getResultList();
			if (!payments.isEmpty()) {
				postponement.setPaymentStatus(payments.get(0).getPaymentStatus());
				postponement.setFeeMinor(payments.get(0).getAmountMinor());
			} else {
				postponement.setPaymentStatus("PENDING");
				postponement.setFeeMinor(paymentType.equals("MODULE") ? 5000L : 10000L);
			}
			result.add(postponement);
		}
		return result;
	}

	@Override
	public Postponement getPostponementDetail(int id) {
		List<Postponement> found = detailQuery("where d.posId = :id", "id", id);
		return found.isEmpty() ? null : found.get(0);
	}

	@Override
	public List<Postponement> listPostponementDetails(boolean includeArchived) {
		return includeArchived ? detailQuery("") : detailQuery("where d.archivedAt is null");
	}

	@Override
	public List<Postponement> listPostponementDetails(boolean includeArchived, int offset, int limit) {
		String where = includeArchived ? "" : "where d.archivedAt is null";
		return detailPageQuery(where, offset, limit);
	}

	@Override
	public long countPostponementDetails(boolean includeArchived) {
		return em.createQuery("select count(d) from Postponement d"
				+ (includeArchived ? "" : " where d.archivedAt is null"), Long.class).getSingleResult();
	}

	@Override
	public List<Postponement> listPostponementDetailsByStudent(String studentId) {
		return detailQuery("where d.studentId = :student and d.archivedAt is null", "student", studentId);
	}

	@Override
	public List<Postponement> listModuleApplicationsByStudent(String studentId, int offset, int limit) {
		return detailPageQuery("where d.studentId = :student and d.groupId is null and d.archivedAt is null",
				offset, limit, "student", studentId);
	}

	@Override
	public long countModuleApplicationsByStudent(String studentId) {
		return em.createQuery("select count(d) from Postponement d where d.studentId = :student "
				+ "and d.groupId is null and d.archivedAt is null", Long.class)
				.setParameter("student", studentId).getSingleResult();
	}

	@Override
	public List<Postponement> listPendingPostponementDetailsByLecturer(String lecturerId) {
		return detailQuery("where d.lectId = :lecturer and d.approval = 'False' and d.archivedAt is null "
				+ "and ((d.groupId is null and exists (select 1 from Payment pay "
				+ "where pay.applicationType = 'MODULE' and pay.applicationId = d.posId "
				+ "and pay.paymentStatus = 'SUCCEEDED')) "
				+ "or (d.groupId is not null and exists (select 1 from Payment pay "
				+ "where pay.applicationType = 'PROGRAMME' and pay.applicationId = d.groupId "
				+ "and pay.paymentStatus = 'SUCCEEDED')))",
				"lecturer", lecturerId);
	}

	@Override
	public List<Postponement> listPendingPostponementDetailsByLecturer(String lecturerId, int offset, int limit) {
		return detailPageQuery("where d.lectId = :lecturer and d.approval = 'False' and d.archivedAt is null "
				+ "and ((d.groupId is null and exists (select 1 from Payment pay "
				+ "where pay.applicationType = 'MODULE' and pay.applicationId = d.posId "
				+ "and pay.paymentStatus = 'SUCCEEDED')) "
				+ "or (d.groupId is not null and exists (select 1 from Payment pay "
				+ "where pay.applicationType = 'PROGRAMME' and pay.applicationId = d.groupId "
				+ "and pay.paymentStatus = 'SUCCEEDED')))",
				offset, limit, "lecturer", lecturerId);
	}

	@Override
	public long countPendingPostponementDetailsByLecturer(String lecturerId) {
		return em.createQuery("select count(d) from Postponement d where d.lectId = :lecturer "
				+ "and d.approval = 'False' and d.archivedAt is null "
				+ "and ((d.groupId is null and exists (select 1 from Payment pay "
				+ "where pay.applicationType = 'MODULE' and pay.applicationId = d.posId "
				+ "and pay.paymentStatus = 'SUCCEEDED')) "
				+ "or (d.groupId is not null and exists (select 1 from Payment pay "
				+ "where pay.applicationType = 'PROGRAMME' and pay.applicationId = d.groupId "
				+ "and pay.paymentStatus = 'SUCCEEDED')))", Long.class)
				.setParameter("lecturer", lecturerId).getSingleResult();
	}

	@Override
	public List<Postponement> listProcessedPostponementDetailsByLecturer(String lecturerId) {
		return detailQuery("where (d.lectId = :lecturer or d.decisionLecturerId = :lecturer) "
				+ "and d.approval in ('True', 'Rejected') and d.archivedAt is null", "lecturer", lecturerId);
	}

	@Override
	public List<Postponement> listProcessedPostponementDetailsByLecturer(String lecturerId, int offset, int limit) {
		return detailPageQuery("where (d.lectId = :lecturer or d.decisionLecturerId = :lecturer) "
				+ "and d.approval in ('True', 'Rejected') and d.archivedAt is null",
				offset, limit, "lecturer", lecturerId);
	}

	@Override
	public long countProcessedPostponementDetailsByLecturer(String lecturerId) {
		return em.createQuery("select count(d) from Postponement d where "
				+ "(d.lectId = :lecturer or d.decisionLecturerId = :lecturer) "
				+ "and d.approval in ('True', 'Rejected') and d.archivedAt is null", Long.class)
				.setParameter("lecturer", lecturerId).getSingleResult();
	}

	@Override
	public List<Postponement> listPostponementDetailsByGroup(int groupId) {
		return detailQuery("where d.groupId = :group and d.archivedAt is null", "group", groupId);
	}

	private void setProgrammePaymentStatus(ProgrammeApplication application) {
		List<com.postponementsystem.domain.Payment> payments = em.createQuery(
				"select pay from Payment pay where pay.applicationType = 'PROGRAMME' "
						+ "and pay.applicationId = :id", com.postponementsystem.domain.Payment.class)
				.setParameter("id", (long) application.getGroupId()).getResultList();
		if (!payments.isEmpty()) {
			application.setPaymentStatus(payments.get(0).getPaymentStatus());
			application.setFeeMinor(payments.get(0).getAmountMinor());
		} else {
			application.setPaymentStatus("PENDING");
			application.setFeeMinor(10000L);
		}
	}

	private List<ProgrammeApplication> applicationQuery(String where, Object... namedParameters) {
		TypedQuery<Object[]> query = em.createQuery(APPLICATION_SELECT + where + " order by pa.groupId",
				Object[].class);
		bind(query, namedParameters);
		List<ProgrammeApplication> applications = new ArrayList<ProgrammeApplication>();
		for (Object[] row : query.getResultList()) {
			ProgrammeApplication application = (ProgrammeApplication) row[0];
			em.detach(application);
			application.setStudentName(name((String) row[1], (String) row[2]));
			application.setCoordinatorName(name((String) row[3], (String) row[4]));
			setProgrammePaymentStatus(application);
			applications.add(application);
		}
		for (ProgrammeApplication application : applications) {
			application.setModules(listPostponementDetailsByGroup(application.getGroupId()));
		}
		return applications;
	}

	private List<ProgrammeApplication> applicationPageQuery(String where, int offset, int limit,
			Object... namedParameters) {
		TypedQuery<Object[]> query = em.createQuery(APPLICATION_SELECT + where + " order by pa.groupId",
				Object[].class);
		bind(query, namedParameters);
		List<Object[]> rows = query.setFirstResult(offset).setMaxResults(limit).getResultList();
		List<ProgrammeApplication> applications = new ArrayList<ProgrammeApplication>();
		List<Integer> groupIds = new ArrayList<Integer>();
		Map<Integer, ProgrammeApplication> applicationsByGroupId = new HashMap<Integer, ProgrammeApplication>();
		for (Object[] row : rows) {
			ProgrammeApplication application = (ProgrammeApplication) row[0];
			em.detach(application);
			application.setStudentName(name((String) row[1], (String) row[2]));
			application.setCoordinatorName(name((String) row[3], (String) row[4]));
			setProgrammePaymentStatus(application);
			applications.add(application);
			groupIds.add(application.getGroupId());
			applicationsByGroupId.put(application.getGroupId(), application);
		}
		if (!groupIds.isEmpty()) {
			List<Object[]> counts = em.createQuery("select p.groupId, count(p), "
					+ "sum(case when p.approval = 'True' then 1 else 0 end), "
					+ "sum(case when p.approval = 'False' then 1 else 0 end), "
					+ "sum(case when p.approval = 'Rejected' then 1 else 0 end), "
					+ "sum(case when p.approval = 'Withdrawn' then 1 else 0 end), min(p.posId) "
					+ "from Postponement p where p.groupId in :groups and p.archivedAt is null "
					+ "group by p.groupId", Object[].class).setParameter("groups", groupIds).getResultList();
			for (Object[] row : counts) {
				ProgrammeApplication application = applicationsByGroupId.get((Integer) row[0]);
				if (application != null) {
					application.setSummaryCounts(((Number) row[1]).intValue(), ((Number) row[2]).intValue(),
							((Number) row[3]).intValue(), ((Number) row[4]).intValue(),
							((Number) row[5]).intValue(), ((Number) row[6]).intValue());
				}
			}
			for (ProgrammeApplication application : applications) {
				if (!application.hasSummaryCounts()) {
					application.setSummaryCounts(0, 0, 0, 0, 0, 0);
				}
			}
		}
		return applications;
	}

	private long countApplications(String where, Object... namedParameters) {
		jakarta.persistence.TypedQuery<Long> query = em.createQuery(
				"select count(pa) from ProgrammeApplication pa " + where, Long.class);
		bind(query, namedParameters);
		return query.getSingleResult();
	}

	@Override
	public ProgrammeApplication getProgrammeApplication(int groupId) {
		List<ProgrammeApplication> found = applicationQuery("where pa.groupId = :group", "group", groupId);
		return found.isEmpty() ? null : found.get(0);
	}

	@Override
	public List<ProgrammeApplication> listProgrammeApplicationsByStudent(String studentId) {
		return applicationQuery("where pa.studentId = :student", "student", studentId);
	}

	@Override
	public List<ProgrammeApplication> listProgrammeApplicationsByStudent(String studentId, int offset, int limit) {
		return applicationPageQuery("where pa.studentId = :student", offset, limit, "student", studentId);
	}

	@Override
	public long countProgrammeApplicationsByStudent(String studentId) {
		return countApplications("where pa.studentId = :student", "student", studentId);
	}

	@Override
	public List<ProgrammeApplication> listProgrammeApplicationsByCoordinator(String coordinatorId) {
		return applicationQuery("where pa.coordinatorId = :coordinator", "coordinator", coordinatorId);
	}

	@Override
	public List<ProgrammeApplication> listProgrammeApplicationsByCoordinator(String coordinatorId, int offset,
			int limit) {
		return applicationPageQuery("where pa.coordinatorId = :coordinator", offset, limit,
				"coordinator", coordinatorId);
	}

	@Override
	public long countProgrammeApplicationsByCoordinator(String coordinatorId) {
		return countApplications("where pa.coordinatorId = :coordinator", "coordinator", coordinatorId);
	}
	@Override
	@Transactional
	public int withdrawIfPending(int id, String studentId) {
		return execute(em.createQuery("update Postponement p set p.approval = 'Withdrawn', p.withdrawnAt = :at, "
				+ "p.version = p.version + 1 "
				+ "where p.posId = :id and p.studentId = :student and p.approval = 'False' and p.archivedAt is null")
				.setParameter("at", now()).setParameter("id", id).setParameter("student", studentId));
	}

	@Override
	@Transactional
	public int reassignPostponement(int id, String newLecturerId, long version) {
		return execute(em.createQuery("update Postponement p set p.lectId = :lecturer, p.version = p.version + 1 "
				+ "where p.posId = :id and p.version = :version and p.archivedAt is null")
				.setParameter("lecturer", newLecturerId).setParameter("id", id).setParameter("version", version));
	}

	@Override
	@Transactional
	public int updatePostponementReason(int id, String reason, long version) {
		return execute(em.createQuery("update Postponement p set p.reason = :reason, p.version = p.version + 1 "
				+ "where p.posId = :id and p.version = :version")
				.setParameter("reason", reason).setParameter("id", id).setParameter("version", version));
	}

	@Override
	@Transactional
	public int updateDecisionDetails(int id, String approval, String decisionLecturerId, String rejectionReason,
			long version) {
		boolean pending = Postponement.PENDING.equalsIgnoreCase(approval);
		return execute(em.createQuery("update Postponement p set p.approval = :approval, "
				+ "p.decisionLecturerId = :lecturer, p.rejectionReason = :reason, p.decisionAt = :at, "
				+ "p.version = p.version + 1 "
				+ "where p.posId = :id and p.version = :version").setParameter("approval", approval)
				.setParameter("lecturer", pending ? null : decisionLecturerId)
				.setParameter("reason", pending ? null : rejectionReason)
				.setParameter("at", pending ? null : now()).setParameter("id", id).setParameter("version", version));
	}

	@Override
	@Transactional
	public int archivePostponement(int id, String archivedBy) {
		return execute(em.createQuery("update Postponement p set p.archivedAt = :at, p.archivedBy = :by, "
				+ "p.version = p.version + 1 "
				+ "where p.posId = :id and p.archivedAt is null").setParameter("at", now())
				.setParameter("by", archivedBy).setParameter("id", id));
	}

	@Override
	@Transactional
	public int restorePostponement(int id) {
		return execute(em.createQuery("update Postponement p set p.archivedAt = null, p.archivedBy = null, "
				+ "p.version = p.version + 1 "
				+ "where p.posId = :id and p.archivedAt is not null").setParameter("id", id));
	}

	@Override
	@Transactional
	public void addHistory(int posId, String eventType, String actor, String previousValue, String newValue,
			String reason) {
		PostponementHistory entry = new PostponementHistory();
		entry.setPosId(posId);
		entry.setEventType(eventType);
		entry.setActor(actor);
		entry.setPreviousValue(previousValue);
		entry.setNewValue(newValue);
		entry.setReason(reason);
		entry.setCreatedAt(now());
		insert(entry);
		em.detach(entry);
	}

	@Override
	public List<PostponementHistory> listHistory(int posId) {
		return detached(em.createQuery("select h from PostponementHistory h where h.posId = :id "
				+ "order by h.historyId", PostponementHistory.class).setParameter("id", posId).getResultList());
	}

	@Override
	public int countPostponementsReferencingStudent(String studentId) {
		return count(em.createQuery("select count(p) from Postponement p where p.studentId = :id", Long.class)
				.setParameter("id", studentId));
	}

	@Override
	public int countPostponementsReferencingModule(String moduleId) {
		return count(em.createQuery("select count(p) from Postponement p where p.moduleId = :id", Long.class)
				.setParameter("id", moduleId));
	}

	@Override
	public int countPostponementsReferencingProgramme(String programmeId) {
		return count(em.createQuery("select count(p) from Postponement p where p.programmeId = :id", Long.class)
				.setParameter("id", programmeId));
	}

	@Override
	public int countPostponementsReferencingLecturer(String lecturerId) {
		return count(em.createQuery("select count(p) from Postponement p "
				+ "where p.lectId = :id or p.decisionLecturerId = :id", Long.class).setParameter("id", lecturerId));
	}

	@Override
	@Transactional
	public int updateProgrammeApplicationCoordinator(int groupId, String coordinatorId) {
		return execute(em.createQuery("update ProgrammeApplication pa set pa.coordinatorId = :coordinator "
				+ "where pa.groupId = :group").setParameter("coordinator", coordinatorId)
				.setParameter("group", groupId));
	}

	@Override
	public List<RegistrationChoice> listRegistrationChoices() {
		List<Object[]> rows = em.createQuery("select e.studentId, s.firstName, s.lastName, o.crn, c.moduleName, "
				+ YEAR_CODE + " from AcademicRegistration r, ProgrammeEnrollment e, Student s, AcademicOffering o, "
				+ "ProgrammeModule pm, ModuleCatalogue c, ProgrammeYear y where e.enrollmentId = r.enrollmentId "
				+ "and s.studentId = e.studentId and o.offeringId = r.offeringId "
				+ "and pm.programmeModuleId = o.programmeModuleId and c.moduleId = pm.moduleId "
				+ "and y.programmeYearId = o.programmeYearId "
				+ "and s.archivedAt is null and o.archivedAt is null order by s.lastName, s.firstName, c.moduleName",
				Object[].class).getResultList();
		List<RegistrationChoice> choices = new ArrayList<RegistrationChoice>();
		for (Object[] row : rows) {
			RegistrationChoice choice = new RegistrationChoice();
			choice.setStudentId((String) row[0]);
			choice.setStudentName(name((String) row[1], (String) row[2]));
			choice.setCrn(((Number) row[3]).intValue());
			choice.setModuleName((String) row[4]);
			choice.setProgrammeId((String) row[5]);
			choices.add(choice);
		}
		return choices;
	}
}
