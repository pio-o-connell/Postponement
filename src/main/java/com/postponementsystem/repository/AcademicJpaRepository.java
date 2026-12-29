package com.postponementsystem.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.academic.AcademicOffering;
import com.postponementsystem.domain.academic.AcademicProgramme;
import com.postponementsystem.domain.academic.AcademicRegistration;
import com.postponementsystem.domain.academic.AcademicSemester;
import com.postponementsystem.domain.academic.AcademicYear;
import com.postponementsystem.domain.academic.ModuleCatalogue;
import com.postponementsystem.domain.academic.ProgrammeEnrollment;
import com.postponementsystem.domain.academic.ProgrammeModule;
import com.postponementsystem.domain.academic.ProgrammeYear;
import com.postponementsystem.dto.OfferingView;

/** Persistence for the normalised academic model (programme, year, module, offering, enrolment, registration). */
@Repository
@Transactional(readOnly = true)
public class AcademicJpaRepository extends AbstractJpaRepository {
	private static final String VIEW_SELECT = "select new com.postponementsystem.dto.OfferingView("
			+ "p.programmeId, p.programmeName, y.yearNumber, c.moduleId, c.moduleName, o.crn, ay.yearName, "
			+ "s.semesterNumber, l.lectId, concat(l.firstName, ' ', l.lastName)) "
			+ "from AcademicOffering o, ProgrammeModule pm, ProgrammeYear y, AcademicProgramme p, ModuleCatalogue c, "
			+ "AcademicSemester s, AcademicYear ay, Lecturer l "
			+ "where pm.programmeModuleId = o.programmeModuleId and y.programmeYearId = o.programmeYearId "
			+ "and p.programmeId = y.programmeId and c.moduleId = pm.moduleId and s.semesterId = o.semesterId "
			+ "and ay.academicYearId = s.academicYearId and l.lectId = o.lecturerId ";

	@Transactional
	public AcademicProgramme insertProgramme(AcademicProgramme programme) {
		return insert(programme);
	}

	@Transactional
	public ProgrammeYear insertYear(ProgrammeYear year) {
		return insert(year);
	}

	@Transactional
	public ModuleCatalogue insertModule(ModuleCatalogue module) {
		return insert(module);
	}

	@Transactional
	public ProgrammeModule insertProgrammeModule(ProgrammeModule programmeModule) {
		return insert(programmeModule);
	}

	@Transactional
	public AcademicYear insertAcademicYear(AcademicYear year) {
		return insert(year);
	}

	@Transactional
	public AcademicSemester insertSemester(AcademicSemester semester) {
		return insert(semester);
	}

	private static final String LIST_SELECT = "select new com.postponementsystem.dto.OfferingView("
			+ "p.programmeId, p.programmeName, y.yearNumber, c.moduleId, c.moduleName, o.crn, ay.yearName, "
			+ "s.semesterNumber, l.lectId, concat(l.firstName, ' ', l.lastName)) "
			+ "from AcademicOffering o join ProgrammeModule pm on pm.programmeModuleId = o.programmeModuleId "
			+ "join ProgrammeYear y on y.programmeYearId = o.programmeYearId "
			+ "join AcademicProgramme p on p.programmeId = y.programmeId "
			+ "join ModuleCatalogue c on c.moduleId = pm.moduleId "
			+ "join AcademicSemester s on s.semesterId = o.semesterId "
			+ "join AcademicYear ay on ay.academicYearId = s.academicYearId "
			+ "left join Lecturer l on l.lectId = o.lecturerId ";

	/** Admin list: every offering including those without a lecturer, active or archived. */
	public List<OfferingView> listOfferings(boolean archived, int offset, int limit) {
		return em.createQuery(LIST_SELECT + "where o.archivedAt is " + (archived ? "not null " : "null ")
				+ "order by p.programmeId, y.yearNumber, c.moduleId, o.crn", OfferingView.class)
				.setFirstResult(offset).setMaxResults(limit).getResultList();
	}

	/** Active offerings of a programme including those without a lecturer, for the assignments view. */
	public List<OfferingView> assignmentsForProgramme(String programmeId) {
		return em.createQuery(LIST_SELECT + "where o.archivedAt is null and p.programmeId = :p "
				+ "order by y.yearNumber, c.moduleId, o.crn", OfferingView.class)
				.setParameter("p", programmeId).getResultList();
	}

	public long countOfferings(boolean archived) {
		return em.createQuery("select count(o) from AcademicOffering o where o.archivedAt is "
				+ (archived ? "not null" : "null"), Long.class).getSingleResult();
	}

	public String moduleCodeOf(int programmeModuleId) {
		return em.createQuery("select pm.moduleId from ProgrammeModule pm where pm.programmeModuleId = :id",
				String.class).setParameter("id", programmeModuleId).getSingleResult();
	}

	@Transactional
	public int updateOffering(int crn, String lecturerId, int semesterId) {
		return execute(em.createQuery("update AcademicOffering o set o.lecturerId = :l, o.semesterId = :s "
				+ "where o.crn = :c").setParameter("l", lecturerId).setParameter("s", semesterId)
				.setParameter("c", crn));
	}

	@Transactional
	public int setOfferingArchived(int crn, boolean archived) {
		return execute(em.createQuery("update AcademicOffering o set o.archivedAt = :a where o.crn = :c")
				.setParameter("a", archived ? timestamp() : null).setParameter("c", crn));
	}

	@Transactional
	public int deleteOffering(int crn) {
		return execute(em.createQuery("delete from AcademicOffering o where o.crn = :c").setParameter("c", crn));
	}

	public boolean offeringInUse(int offeringId, String moduleCode, int crn) {
		long registrations = em.createQuery("select count(r) from AcademicRegistration r where r.offeringId = :o",
				Long.class).setParameter("o", offeringId).getSingleResult();
		long postponements = em.createQuery("select count(p) from Postponement p where p.moduleId = :m "
				+ "and p.crnValue = :c", Long.class).setParameter("m", moduleCode).setParameter("c", crn)
				.getSingleResult();
		return registrations + postponements > 0;
	}

	private boolean legacyRowExists(String sql, Object... params) {
		var query = em.createNativeQuery(sql);
		for (int i = 0; i < params.length; i++) {
			query.setParameter(i + 1, params[i]);
		}
		return ((Number) query.getSingleResult()).intValue() > 0;
	}

	private void legacyUpdate(String sql, Object... params) {
		var query = em.createNativeQuery(sql);
		for (int i = 0; i < params.length; i++) {
			query.setParameter(i + 1, params[i]);
		}
		query.executeUpdate();
	}

	/**
	 * Compatibility bridge: postponements still reference the legacy modules table through a foreign key,
	 * so each offering keeps a matching legacy row until that key is moved onto module_offering. The legacy
	 * programme and semester ids follow the existing CODE_Yn and CODE_Yn_Sn convention.
	 */
	@Transactional
	public void syncLegacyModule(OfferingView v, int numYears, String coordinatorId, boolean archived) {
		String programmeId = v.programmeCode() + "_Y" + v.yearNumber();
		String semesterId = programmeId + "_S" + v.semesterNumber();
		if (!legacyRowExists("select count(*) from programme where Programme_ID = ?1", programmeId)) {
			legacyUpdate("insert into programme (Programme_ID, Num_Years, Coord_ID, Prog_Year) values (?1, ?2, ?3, ?4)",
					programmeId, numYears, coordinatorId, v.yearNumber());
		}
		String start = v.semesterNumber() == 1 ? "Sept" : "Jan";
		String finish = v.semesterNumber() == 1 ? "Dec" : "May";
		if (!legacyRowExists("select count(*) from semester where Semester_ID = ?1", semesterId)) {
			legacyUpdate("insert into semester (Semester_ID, Programme_ID, StartDate, FinishDate) "
					+ "values (?1, ?2, ?3, ?4)", semesterId, programmeId, start, finish);
		}
		java.sql.Timestamp archivedAt = archived ? java.sql.Timestamp.valueOf(timestamp()) : null;
		if (legacyRowExists("select count(*) from modules where CRN = ?1", v.crn())) {
			legacyUpdate("update modules set Module_ID = ?1, Name = ?2, Lect_ID = ?3, Semester_ID = ?4, "
					+ "Archived_At = ?5 where CRN = ?6", v.moduleCode(), v.moduleName(), v.lecturerId(), semesterId,
					archivedAt, v.crn());
		} else {
			legacyUpdate("insert into modules (Module_ID, CRN, Name, Lect_ID, Semester_ID, Archived_At) "
					+ "values (?1, ?2, ?3, ?4, ?5, ?6)", v.moduleCode(), v.crn(), v.moduleName(), v.lecturerId(),
					semesterId, archivedAt);
		}
	}

	@Transactional
	public void deleteLegacyModule(int crn) {
		legacyUpdate("delete from modules where CRN = ?1", crn);
	}

	public Optional<OfferingView> offeringViewByCrn(int crn) {
		return em.createQuery(LIST_SELECT + "where o.crn = :c", OfferingView.class).setParameter("c", crn)
				.getResultStream().findFirst();
	}

	public boolean isArchived(int crn) {
		return findOfferingByCrn(crn).map(o -> o.getArchivedAt() != null).orElse(false);
	}

	@Transactional
	public AcademicOffering insertOffering(AcademicOffering offering) {
		return insert(offering);
	}

	@Transactional
	public ProgrammeEnrollment insertEnrollment(ProgrammeEnrollment enrollment) {
		return insert(enrollment);
	}

	@Transactional
	public AcademicRegistration insertRegistration(AcademicRegistration registration) {
		return insert(registration);
	}

	public Optional<AcademicProgramme> findProgramme(String programmeId) {
		return Optional.ofNullable(detached(em.find(AcademicProgramme.class, programmeId)));
	}

	public Optional<ProgrammeYear> findYear(String programmeId, int yearNumber) {
		return em.createQuery("select y from ProgrammeYear y where y.programmeId = :p and y.yearNumber = :n",
				ProgrammeYear.class).setParameter("p", programmeId).setParameter("n", yearNumber).getResultStream()
				.findFirst().map(this::detached);
	}

	public Optional<ProgrammeYear> findYearById(int programmeYearId) {
		return Optional.ofNullable(detached(em.find(ProgrammeYear.class, programmeYearId)));
	}

	public boolean moduleExists(String moduleId) {
		return em.find(ModuleCatalogue.class, moduleId) != null;
	}

	public Optional<ProgrammeModule> findProgrammeModule(String programmeId, String moduleId) {
		return em.createQuery("select pm from ProgrammeModule pm where pm.programmeId = :p and pm.moduleId = :m",
				ProgrammeModule.class).setParameter("p", programmeId).setParameter("m", moduleId).getResultStream()
				.findFirst().map(this::detached);
	}

	public Optional<AcademicYear> findAcademicYear(String yearName) {
		return em.createQuery("select a from AcademicYear a where a.yearName = :n", AcademicYear.class)
				.setParameter("n", yearName).getResultStream().findFirst().map(this::detached);
	}

	public Optional<AcademicSemester> findSemester(int academicYearId, int semesterNumber) {
		return em.createQuery("select s from AcademicSemester s where s.academicYearId = :a "
				+ "and s.semesterNumber = :n", AcademicSemester.class).setParameter("a", academicYearId)
				.setParameter("n", semesterNumber).getResultStream().findFirst().map(this::detached);
	}

	public Optional<AcademicOffering> findOfferingByCrn(int crn) {
		return em.createQuery("select o from AcademicOffering o where o.crn = :c", AcademicOffering.class)
				.setParameter("c", crn).getResultStream().findFirst().map(this::detached);
	}

	public Optional<ProgrammeEnrollment> findActiveEnrollment(String studentId, String programmeId) {
		return em.createQuery("select e from ProgrammeEnrollment e where e.studentId = :s and e.programmeId = :p "
				+ "and e.enrollmentStatus = 'ACTIVE'", ProgrammeEnrollment.class).setParameter("s", studentId)
				.setParameter("p", programmeId).getResultStream().findFirst().map(this::detached);
	}

	/** Removes the student's registrations whose CRN is not in {@code keepCrns}. */
	@Transactional
	public int deleteRegistrationsExcept(String studentId, List<Integer> keepCrns) {
		String keep = keepCrns.isEmpty() ? ""
				: " and r.offeringId not in (select o.offeringId from AcademicOffering o where o.crn in :crns)";
		jakarta.persistence.Query query = em.createQuery("delete from AcademicRegistration r where r.enrollmentId in "
				+ "(select e.enrollmentId from ProgrammeEnrollment e where e.studentId = :s)" + keep)
				.setParameter("s", studentId);
		if (!keepCrns.isEmpty()) {
			query.setParameter("crns", keepCrns);
		}
		return execute(query);
	}

	public boolean isRegistered(int enrollmentId, int offeringId) {
		return count(em.createQuery("select count(r) from AcademicRegistration r where r.enrollmentId = :e "
				+ "and r.offeringId = :o", Long.class).setParameter("e", enrollmentId)
				.setParameter("o", offeringId)) > 0;
	}

	public boolean lecturerExists(String lecturerId) {
		return count(em.createQuery("select count(l) from Lecturer l where l.lectId = :l", Long.class)
				.setParameter("l", lecturerId)) > 0;
	}

	public boolean studentExists(String studentId) {
		return count(em.createQuery("select count(s) from Student s where s.studentId = :s", Long.class)
				.setParameter("s", studentId)) > 0;
	}

	public com.postponementsystem.dto.AcademicChoices choices() {
		return new com.postponementsystem.dto.AcademicChoices(
				em.createQuery("select new com.postponementsystem.dto.AcademicChoices$ProgrammeOption("
						+ "p.programmeId, p.programmeName, p.numYears) from AcademicProgramme p "
						+ "where p.archivedAt is null order by p.programmeId",
						com.postponementsystem.dto.AcademicChoices.ProgrammeOption.class).getResultList(),
				em.createQuery("select new com.postponementsystem.dto.AcademicChoices$ModuleOption("
						+ "pm.programmeId, c.moduleId, c.moduleName) from ProgrammeModule pm, ModuleCatalogue c "
						+ "where c.moduleId = pm.moduleId order by pm.programmeId, c.moduleId",
						com.postponementsystem.dto.AcademicChoices.ModuleOption.class).getResultList(),
				em.createQuery("select new com.postponementsystem.dto.AcademicChoices$SemesterOption("
						+ "a.yearName, s.semesterNumber) from AcademicSemester s, AcademicYear a "
						+ "where a.academicYearId = s.academicYearId order by a.yearName, s.semesterNumber",
						com.postponementsystem.dto.AcademicChoices.SemesterOption.class).getResultList(),
				em.createQuery("select a.yearName from AcademicYear a order by a.yearName", String.class)
						.getResultList());
	}

	public Optional<OfferingView> offeringForPostponement(int posId) {
		return em.createQuery(VIEW_SELECT + "and o.offeringId = (select r.offeringId from AcademicRegistration r, "
				+ "PostponementAcademicLink k where k.posId = :pos and r.registrationId = k.registrationId)",
				OfferingView.class).setParameter("pos", posId).getResultStream().findFirst();
	}

	public List<OfferingView> offeringsForProgramme(String programmeId) {
		return em.createQuery(VIEW_SELECT + "and p.programmeId = :p order by y.yearNumber, c.moduleId, o.crn",
				OfferingView.class).setParameter("p", programmeId).getResultList();
	}

	public List<OfferingView> offeringsForLecturer(String lecturerId) {
		return em.createQuery(VIEW_SELECT + "and o.lecturerId = :l order by p.programmeId, y.yearNumber, o.crn",
				OfferingView.class).setParameter("l", lecturerId).getResultList();
	}

	/** Active offerings of one programme year, including those with no lecturer yet. */
	public List<OfferingView> activeOfferingsForProgrammeYear(String programmeId, int yearNumber) {
		return em.createQuery(LIST_SELECT + "where o.archivedAt is null and p.programmeId = :p "
				+ "and y.yearNumber = :y order by c.moduleId, o.crn", OfferingView.class)
				.setParameter("p", programmeId).setParameter("y", yearNumber).getResultList();
	}

	public List<OfferingView> offeringsForModuleCode(String moduleCode) {
		return em.createQuery(LIST_SELECT + "where o.archivedAt is null and c.moduleId = :m "
				+ "order by p.programmeId, y.yearNumber, o.crn", OfferingView.class)
				.setParameter("m", moduleCode).getResultList();
	}

	public List<OfferingView> registeredOfferings(String studentId) {
		return em.createQuery(LIST_SELECT + "where o.offeringId in (select r.offeringId from AcademicRegistration r, "
				+ "ProgrammeEnrollment e where e.enrollmentId = r.enrollmentId and e.studentId = :s "
				+ "and r.registrationStatus = 'ACTIVE') order by p.programmeId, y.yearNumber, o.crn",
				OfferingView.class).setParameter("s", studentId).getResultList();
	}

	public List<com.postponementsystem.dto.EnrolmentView> enrolmentsForStudents(List<String> studentIds) {
		if (studentIds.isEmpty()) {
			return List.of();
		}
		return em.createQuery("select new com.postponementsystem.dto.EnrolmentView(e.studentId, p.programmeId, "
				+ "p.programmeName, y.yearNumber) from ProgrammeEnrollment e "
				+ "join ProgrammeYear y on y.programmeYearId = e.programmeYearId "
				+ "join AcademicProgramme p on p.programmeId = e.programmeId "
				+ "where e.studentId in :ids and e.enrollmentStatus = 'ACTIVE' "
				+ "order by e.studentId, p.programmeId", com.postponementsystem.dto.EnrolmentView.class)
				.setParameter("ids", studentIds).getResultList();
	}

	@Transactional
	public int setEnrolmentYear(String studentId, String programmeId, int programmeYearId) {
		return execute(em.createQuery("update ProgrammeEnrollment e set e.programmeYearId = :y "
				+ "where e.studentId = :s and e.programmeId = :p and e.enrollmentStatus = 'ACTIVE'")
				.setParameter("y", programmeYearId).setParameter("s", studentId).setParameter("p", programmeId));
	}

	/** Admin programme list; coordinator name and module count are shown so nothing is looked up by id. */
	public List<com.postponementsystem.dto.ProgrammeRow> listProgrammes(boolean archived, int offset, int limit) {
		return em.createQuery("select new com.postponementsystem.dto.ProgrammeRow(p.programmeId, p.programmeName, "
				+ "p.numYears, p.coordinatorId, concat(l.firstName, ' ', l.lastName), "
				+ "(select count(pm) from ProgrammeModule pm where pm.programmeId = p.programmeId)) "
				+ "from AcademicProgramme p left join Lecturer l on l.lectId = p.coordinatorId "
				+ "where p.archivedAt is " + (archived ? "not null " : "null ") + "order by p.programmeId",
				com.postponementsystem.dto.ProgrammeRow.class).setFirstResult(offset).setMaxResults(limit)
				.getResultList();
	}

	public long countProgrammes(boolean archived) {
		return em.createQuery("select count(p) from AcademicProgramme p where p.archivedAt is "
				+ (archived ? "not null" : "null"), Long.class).getSingleResult();
	}

	public Optional<com.postponementsystem.dto.ProgrammeRow> programmeRow(String programmeId) {
		return em.createQuery("select new com.postponementsystem.dto.ProgrammeRow(p.programmeId, p.programmeName, "
				+ "p.numYears, p.coordinatorId, concat(l.firstName, ' ', l.lastName), "
				+ "(select count(pm) from ProgrammeModule pm where pm.programmeId = p.programmeId)) "
				+ "from AcademicProgramme p left join Lecturer l on l.lectId = p.coordinatorId "
				+ "where p.programmeId = :p", com.postponementsystem.dto.ProgrammeRow.class)
				.setParameter("p", programmeId).getResultStream().findFirst();
	}

	@Transactional
	public int updateProgramme(String programmeId, String name, int numYears, String coordinatorId) {
		return execute(em.createQuery("update AcademicProgramme p set p.programmeName = :n, p.numYears = :y, "
				+ "p.coordinatorId = :c where p.programmeId = :p").setParameter("n", name)
				.setParameter("y", numYears).setParameter("c", coordinatorId).setParameter("p", programmeId));
	}

	@Transactional
	public int setProgrammeArchived(String programmeId, boolean archived) {
		return execute(em.createQuery("update AcademicProgramme p set p.archivedAt = :a where p.programmeId = :p")
				.setParameter("a", archived ? timestamp() : null).setParameter("p", programmeId));
	}

	/** A programme is in use once any of its years has an offering or an enrolment. */
	public boolean programmeInUse(String programmeId) {
		long offerings = em.createQuery("select count(o) from AcademicOffering o where o.programmeYearId in "
				+ "(select y.programmeYearId from ProgrammeYear y where y.programmeId = :p)", Long.class)
				.setParameter("p", programmeId).getSingleResult();
		long enrolments = em.createQuery("select count(e) from ProgrammeEnrollment e where e.programmeId = :p",
				Long.class).setParameter("p", programmeId).getSingleResult();
		return offerings + enrolments > 0;
	}

	@Transactional
	public void deleteProgramme(String programmeId) {
		execute(em.createQuery("delete from ProgrammeModule pm where pm.programmeId = :p")
				.setParameter("p", programmeId));
		execute(em.createQuery("delete from ProgrammeYear y where y.programmeId = :p")
				.setParameter("p", programmeId));
		execute(em.createQuery("delete from AcademicProgramme p where p.programmeId = :p")
				.setParameter("p", programmeId));
	}

	/** Keeps the legacy programme row of a programme year in step with the coordinator (bridge, Phase 7). */
	@Transactional
	public void syncLegacyProgramme(String programmeId, int numYears, String coordinatorId) {
		for (int year = 1; year <= numYears; year++) {
			legacyUpdate("update programme set Num_Years = ?1, Coord_ID = ?2 where Programme_ID = ?3", numYears,
					coordinatorId, programmeId + "_Y" + year);
		}
	}

	public static LocalDateTime timestamp() {
		return LocalDateTime.now().withNano(0);
	}
}
