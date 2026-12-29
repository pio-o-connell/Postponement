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

	public List<OfferingView> registeredOfferings(String studentId) {
		return em.createQuery(VIEW_SELECT + "and o.offeringId in (select r.offeringId from AcademicRegistration r, "
				+ "ProgrammeEnrollment e where e.enrollmentId = r.enrollmentId and e.studentId = :s "
				+ "and r.registrationStatus = 'ACTIVE') order by p.programmeId, y.yearNumber, o.crn",
				OfferingView.class).setParameter("s", studentId).getResultList();
	}

	public static LocalDateTime timestamp() {
		return LocalDateTime.now().withNano(0);
	}
}
