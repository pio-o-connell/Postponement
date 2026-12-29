package com.postponementsystem.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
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
import com.postponementsystem.repository.AcademicJpaRepository;

/**
 * Rules for the normalised academic model that the database cannot express: a module must belong to the
 * programme before it is offered, a year cannot exceed the programme duration, a student has one active
 * enrolment per programme, and a registration must be for an offering of the student's own programme.
 * Nothing is inferred from naming conventions; every relationship is an explicit record.
 */
@Service
@Transactional
public class AcademicStructureService {
	private final AcademicJpaRepository repository;

	@Autowired
	public AcademicStructureService(AcademicJpaRepository repository) {
		this.repository = repository;
	}

	/** Creates the programme and its years 1..numYears. */
	public AcademicProgramme createProgramme(String programmeId, String name, int numYears, String coordinatorId) {
		require(programmeId, "programme code");
		require(name, "programme name");
		if (numYears < 1 || numYears > 10) {
			throw new IllegalArgumentException("A programme must last between 1 and 10 years");
		}
		if (repository.findProgramme(programmeId).isPresent()) {
			throw new IllegalArgumentException("Programme " + programmeId + " already exists");
		}
		if (coordinatorId != null && !repository.lecturerExists(coordinatorId)) {
			throw new IllegalArgumentException("Unknown coordinator " + coordinatorId);
		}
		AcademicProgramme programme = repository
				.insertProgramme(new AcademicProgramme(programmeId, name, numYears, coordinatorId));
		for (int year = 1; year <= numYears; year++) {
			repository.insertYear(new ProgrammeYear(programmeId, year));
		}
		return programme;
	}

	/** Adds a module to a programme, creating the reusable catalogue entry the first time the code is used. */
	public ProgrammeModule addModuleToProgramme(String programmeId, String moduleId, String moduleName) {
		requireProgramme(programmeId);
		require(moduleId, "module code");
		if (!repository.moduleExists(moduleId)) {
			require(moduleName, "module name");
			repository.insertModule(new ModuleCatalogue(moduleId, moduleName));
		}
		if (repository.findProgrammeModule(programmeId, moduleId).isPresent()) {
			throw new IllegalArgumentException("Module " + moduleId + " is already part of " + programmeId);
		}
		return repository.insertProgrammeModule(new ProgrammeModule(programmeId, moduleId));
	}

	public AcademicYear createAcademicYear(String yearName, LocalDate start, LocalDate end) {
		require(yearName, "academic year");
		if (start == null || end == null || !end.isAfter(start)) {
			throw new IllegalArgumentException("The academic year must end after it starts");
		}
		if (repository.findAcademicYear(yearName).isPresent()) {
			throw new IllegalArgumentException("Academic year " + yearName + " already exists");
		}
		return repository.insertAcademicYear(new AcademicYear(yearName, start, end));
	}

	public AcademicSemester createSemester(String yearName, int semesterNumber, LocalDate start, LocalDate end) {
		AcademicYear year = repository.findAcademicYear(yearName)
				.orElseThrow(() -> new IllegalArgumentException("Unknown academic year " + yearName));
		if (semesterNumber < 1 || start == null || end == null || !end.isAfter(start)) {
			throw new IllegalArgumentException("A semester needs a positive number and an end after its start");
		}
		if (start.isBefore(year.getStartDate()) || end.isAfter(year.getEndDate())) {
			throw new IllegalArgumentException("The semester must fall inside academic year " + yearName);
		}
		if (repository.findSemester(year.getAcademicYearId(), semesterNumber).isPresent()) {
			throw new IllegalArgumentException("Semester " + semesterNumber + " already exists in " + yearName);
		}
		return repository.insertSemester(new AcademicSemester(year.getAcademicYearId(), semesterNumber, start, end));
	}

	/** Creates an offering; the CRN must be new and the module must already belong to the programme. */
	public AcademicOffering createOffering(String programmeId, int yearNumber, String moduleId, String academicYear,
			int semesterNumber, int crn, String lecturerId) {
		ProgrammeYear year = repository.findYear(programmeId, yearNumber).orElseThrow(
				() -> new IllegalArgumentException("Programme " + programmeId + " has no year " + yearNumber));
		ProgrammeModule programmeModule = repository.findProgrammeModule(programmeId, moduleId)
				.orElseThrow(() -> new IllegalArgumentException(
						"Module " + moduleId + " is not part of programme " + programmeId));
		AcademicYear calendarYear = repository.findAcademicYear(academicYear)
				.orElseThrow(() -> new IllegalArgumentException("Unknown academic year " + academicYear));
		AcademicSemester semester = repository.findSemester(calendarYear.getAcademicYearId(), semesterNumber)
				.orElseThrow(() -> new IllegalArgumentException(
						"Academic year " + academicYear + " has no semester " + semesterNumber));
		if (crn <= 0) {
			throw new IllegalArgumentException("The CRN must be a positive number");
		}
		if (repository.findOfferingByCrn(crn).isPresent()) {
			throw new IllegalArgumentException("CRN " + crn + " is already used by another offering");
		}
		if (lecturerId == null || !repository.lecturerExists(lecturerId)) {
			throw new IllegalArgumentException("Choose an existing lecturer for the offering");
		}
		return repository.insertOffering(new AcademicOffering(programmeModule.getProgrammeModuleId(),
				year.getProgrammeYearId(), semester.getSemesterId(), crn, lecturerId));
	}

	/** One active enrolment per student and programme; the year must exist in that programme. */
	public ProgrammeEnrollment enrol(String studentId, String programmeId, int yearNumber, LocalDate startDate) {
		if (!repository.studentExists(studentId)) {
			throw new IllegalArgumentException("Unknown student " + studentId);
		}
		requireProgramme(programmeId);
		ProgrammeYear year = repository.findYear(programmeId, yearNumber).orElseThrow(
				() -> new IllegalArgumentException("Programme " + programmeId + " has no year " + yearNumber));
		if (repository.findActiveEnrollment(studentId, programmeId).isPresent()) {
			throw new IllegalStateException("Student " + studentId + " is already enrolled on " + programmeId);
		}
		return repository.insertEnrollment(new ProgrammeEnrollment(studentId, programmeId,
				year.getProgrammeYearId(), startDate == null ? LocalDate.now() : startDate));
	}

	/** Registers the student's active enrolment on the programme for the offering with this CRN. */
	public AcademicRegistration register(String studentId, String programmeId, int crn) {
		ProgrammeEnrollment enrollment = repository.findActiveEnrollment(studentId, programmeId).orElseThrow(
				() -> new IllegalStateException("Student " + studentId + " is not enrolled on " + programmeId));
		AcademicOffering offering = repository.findOfferingByCrn(crn)
				.orElseThrow(() -> new IllegalArgumentException("No offering has CRN " + crn));
		ProgrammeYear offeringYear = repository.findYearById(offering.getProgrammeYearId())
				.orElseThrow(() -> new IllegalStateException("Offering " + crn + " has no programme year"));
		if (!offeringYear.getProgrammeId().equalsIgnoreCase(programmeId)) {
			throw new IllegalArgumentException("CRN " + crn + " belongs to programme "
					+ offeringYear.getProgrammeId() + ", not " + programmeId);
		}
		if (offering.getArchivedAt() != null) {
			throw new IllegalArgumentException("CRN " + crn + " is archived");
		}
		if (repository.isRegistered(enrollment.getEnrollmentId(), offering.getOfferingId())) {
			throw new IllegalStateException("Student " + studentId + " is already registered for CRN " + crn);
		}
		return repository.insertRegistration(new AcademicRegistration(enrollment.getEnrollmentId(),
				offering.getOfferingId(), AcademicJpaRepository.timestamp()));
	}

	@Transactional(readOnly = true)
	public com.postponementsystem.dto.AcademicChoices choices() {
		return repository.choices();
	}

	@Transactional(readOnly = true)
	public java.util.Optional<OfferingView> offeringForPostponement(int posId) {
		return repository.offeringForPostponement(posId);
	}

	@Transactional(readOnly = true)
	public List<OfferingView> offeringsForProgramme(String programmeId) {
		return repository.offeringsForProgramme(programmeId);
	}

	@Transactional(readOnly = true)
	public List<OfferingView> offeringsForLecturer(String lecturerId) {
		return repository.offeringsForLecturer(lecturerId);
	}

	@Transactional(readOnly = true)
	public List<OfferingView> registeredOfferings(String studentId) {
		return repository.registeredOfferings(studentId);
	}

	private void requireProgramme(String programmeId) {
		if (repository.findProgramme(programmeId).isEmpty()) {
			throw new IllegalArgumentException("Unknown programme " + programmeId);
		}
	}

	private static void require(String value, String what) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException("The " + what + " is required");
		}
	}
}
