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
 * Rules for the normalised academic model: a module must belong to the programme before it is offered,
 * a year cannot exceed the programme duration, a student has one active enrolment per programme,
 * and a registration must be for an offering of the student's own programme.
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
		AcademicOffering created = repository.insertOffering(new AcademicOffering(programmeModule.getProgrammeModuleId(),
				year.getProgrammeYearId(), semester.getSemesterId(), crn, lecturerId));
		return created;
	}

	/** One active enrolment per student and programme; the year must exist in that programme. */
	public ProgrammeEnrollment enrol(String studentId, String programmeId, int yearNumber, LocalDate startDate) {
		if (!repository.studentExists(studentId)) {
			throw new IllegalArgumentException("Unknown student " + studentId);
		}
		requireAvailableProgramme(programmeId);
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
		requireAvailableProgramme(programmeId);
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
		if (offering.getProgrammeYearId() != enrollment.getProgrammeYearId()) {
			throw new IllegalArgumentException("CRN " + crn + " does not belong to the student's enrolment year");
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

	/**
	 * Replaces a student's module registrations with the given CRNs.
	 * The programme and year come from the offering itself, never from a naming convention. CRNs that
	 * have no offering yet are returned so the caller can report them instead of hiding the gap.
	 */
	public List<Integer> replaceRegistrations(String studentId, List<Integer> crns) {
		List<Integer> missing = new java.util.ArrayList<>();
		List<Integer> mirrored = new java.util.ArrayList<>();
		for (Integer crn : crns) {
			AcademicOffering offering = repository.findOfferingByCrn(crn).orElse(null);
			if (offering == null || offering.getArchivedAt() != null) {
				missing.add(crn);
				continue;
			}
			ProgrammeYear year = repository.findYearById(offering.getProgrammeYearId()).orElseThrow(
					() -> new IllegalStateException("Offering " + crn + " has no programme year"));
			AcademicProgramme programme = repository.findProgramme(year.getProgrammeId()).orElseThrow(
					() -> new IllegalStateException("Offering " + crn + " has no programme"));
			if (programme.getArchivedAt() != null) {
				missing.add(crn);
				continue;
			}
			ProgrammeEnrollment enrollment = repository.findActiveEnrollment(studentId, year.getProgrammeId())
					.orElseGet(() -> repository.insertEnrollment(new ProgrammeEnrollment(studentId,
							year.getProgrammeId(), year.getProgrammeYearId(), LocalDate.now())));
			if (!repository.isRegistered(enrollment.getEnrollmentId(), offering.getOfferingId())) {
				repository.insertRegistration(new AcademicRegistration(enrollment.getEnrollmentId(),
						offering.getOfferingId(), AcademicJpaRepository.timestamp()));
			}
			mirrored.add(crn);
		}
		repository.deleteRegistrationsExcept(studentId, mirrored);
		return missing;
	}

	/** Changes the lecturer and the academic year/semester of an offering; the CRN, module and year are fixed. */
	public void updateOffering(int crn, String lecturerId, String academicYear, int semesterNumber) {
		AcademicOffering offering = repository.findOfferingByCrn(crn)
				.orElseThrow(() -> new IllegalArgumentException("No offering has CRN " + crn));
		AcademicYear calendarYear = repository.findAcademicYear(academicYear)
				.orElseThrow(() -> new IllegalArgumentException("Unknown academic year " + academicYear));
		AcademicSemester semester = repository.findSemester(calendarYear.getAcademicYearId(), semesterNumber)
				.orElseThrow(() -> new IllegalArgumentException(
						"Academic year " + academicYear + " has no semester " + semesterNumber));
		String lecturer = lecturerId == null || lecturerId.isBlank() ? null : lecturerId;
		if (lecturer != null && !repository.lecturerExists(lecturer)) {
			throw new IllegalArgumentException("Choose an existing lecturer for the offering");
		}
		repository.updateOffering(offering.getCrn(), lecturer, semester.getSemesterId());
	}

	public void restoreOffering(int crn) {
		repository.setOfferingArchived(crn, false);
	}

	/** Deletes an unused offering; one with registrations or postponements is archived to keep its history. */
	public boolean removeOffering(int crn) {
		AcademicOffering offering = repository.findOfferingByCrn(crn)
				.orElseThrow(() -> new IllegalArgumentException("No offering has CRN " + crn));
		if (repository.offeringInUse(offering.getOfferingId(), crn)) {
			repository.setOfferingArchived(crn, true);
				return true;
		}
		repository.deleteOffering(crn);
		return false;
	}

	@Transactional(readOnly = true)
	public com.postponementsystem.dto.PagedResult<OfferingView> offeringPage(boolean archived, int page) {
		int size = com.postponementsystem.dto.PagedResult.PAGE_SIZE;
		long total = repository.countOfferings(archived);
		int totalPages = (int) ((total + size - 1) / size);
		int safePage = totalPages == 0 ? 0 : Math.min(Math.max(0, page), totalPages - 1);
		return new com.postponementsystem.dto.PagedResult<>(
				repository.listOfferings(archived, safePage * size, size), safePage, size, total);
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
	public List<OfferingView> assignmentsForProgramme(String programmeId) {
		return repository.assignmentsForProgramme(programmeId);
	}

	@Transactional(readOnly = true)
	public java.util.Map<Integer, OfferingView> offeringsByCrn(java.util.Collection<Integer> crns) {
		java.util.Map<Integer, OfferingView> found = new java.util.HashMap<>();
		for (Integer crn : new java.util.HashSet<>(crns)) {
			repository.offeringViewByCrn(crn).ifPresent(view -> found.put(crn, view));
		}
		return found;
	}

	@Transactional(readOnly = true)
	public List<OfferingView> offeringsForLecturer(String lecturerId) {
		return repository.offeringsForLecturer(lecturerId);
	}

	/** Groups offerings under "academic year - Semester n" headings, then programme, keeping the input order. */
	public static java.util.Map<String, List<OfferingView>> groupBySemester(List<OfferingView> offerings) {
		java.util.Map<String, List<OfferingView>> groups = new java.util.TreeMap<>();
		for (OfferingView o : offerings) {
			groups.computeIfAbsent(o.academicYear() + " - Semester " + o.semesterNumber(),
					k -> new java.util.ArrayList<>()).add(o);
		}
		groups.values().forEach(list -> list.sort(java.util.Comparator.comparing(OfferingView::programmeCode)
				.thenComparingInt(OfferingView::yearNumber).thenComparingInt(OfferingView::crn)));
		return groups;
	}

	@Transactional(readOnly = true)
	public List<com.postponementsystem.dto.ProgrammeRow> coordinatedProgrammes(String lecturerId) {
		return repository.listProgrammes(false, 0, Integer.MAX_VALUE).stream()
				.filter(p -> lecturerId.equals(p.coordinatorId())).toList();
	}

	@Transactional(readOnly = true)
	public List<OfferingView> registeredOfferings(String studentId) {
		return repository.registeredOfferings(studentId);
	}

	/** Active registered offerings, i.e. what the student can still apply to postpone. */
	@Transactional(readOnly = true)
	public List<OfferingView> activeRegisteredOfferings(String studentId) {
		return repository.activeRegisteredOfferings(studentId);
	}

	@Transactional(readOnly = true, noRollbackFor = org.springframework.dao.EmptyResultDataAccessException.class)
	public OfferingView offeringByCrn(int crn) {
		return repository.offeringViewByCrn(crn)
				.orElseThrow(() -> new org.springframework.dao.EmptyResultDataAccessException(1));
	}

	@Transactional(readOnly = true)
	public List<com.postponementsystem.dto.EnrolmentView> enrolmentsFor(List<String> studentIds) {
		return repository.enrolmentsForStudents(studentIds);
	}

	/** Active offerings of one programme year; these are the only modules a student of that year can pick. */
	@Transactional(readOnly = true)
	public List<OfferingView> offeringsForModuleCode(String moduleCode) {
		return repository.offeringsForModuleCode(moduleCode);
	}

	public List<OfferingView> offeringsForProgrammeYear(String programmeId, int yearNumber) {
		return repository.activeOfferingsForProgrammeYear(programmeId, yearNumber);
	}

	/**
	 * Checks that every CRN is an active offering of exactly this programme and year, so nothing is inferred.
	 */
	@Transactional(readOnly = true)
	public void requireOfferingsIn(String programmeId, int yearNumber, List<Integer> crns) {
		requireProgramme(programmeId);
		repository.findYear(programmeId, yearNumber).orElseThrow(
				() -> new IllegalArgumentException("Programme " + programmeId + " has no year " + yearNumber));
		java.util.Set<Integer> allowed = new java.util.HashSet<>();
		offeringsForProgrammeYear(programmeId, yearNumber).forEach(offering -> allowed.add(offering.crn()));
		for (Integer crn : crns) {
			if (!allowed.contains(crn)) {
				throw new IllegalArgumentException(
						"CRN " + crn + " is not an active offering of " + programmeId + " year " + yearNumber);
			}
		}
	}

	/** The enrolment follows the year the student has just been registered for. */
	public void setEnrolmentYear(String studentId, String programmeId, int yearNumber) {
		ProgrammeYear year = repository.findYear(programmeId, yearNumber).orElseThrow(
				() -> new IllegalArgumentException("Programme " + programmeId + " has no year " + yearNumber));
		repository.setEnrolmentYear(studentId, programmeId, year.getProgrammeYearId());
	}

	/** The programme year (e.g. KCLDC_Y1) of the student's active enrolment, from explicit enrolment data. */
	@Transactional(readOnly = true, noRollbackFor = org.springframework.dao.EmptyResultDataAccessException.class)
	public String studentProgrammeYear(String studentId) {
		return repository.currentYearCode(studentId)
				.orElseThrow(() -> new org.springframework.dao.EmptyResultDataAccessException(1));
	}

	/**
	 * Replaces every registration of the student with the given offerings of one programme year and moves
	 * the enrolment to that year. Every rule is checked before anything is changed.
	 */
	public void replaceStudentRegistrations(String studentId, String programmeId, int yearNumber,
			List<Integer> crns, boolean confirmed) {
		if (studentId == null || studentId.isBlank() || !repository.lockStudent(studentId)) {
			throw new IllegalArgumentException("The selected student does not exist.");
		}
		if (programmeId == null || programmeId.isBlank()) {
			throw new IllegalArgumentException("Select a programme.");
		}
		AcademicProgramme programme = repository.findProgramme(programmeId).orElse(null);
		if (programme == null || programme.getArchivedAt() != null) {
			throw new IllegalArgumentException("Select an available programme.");
		}
		if (crns == null || crns.isEmpty()) {
			throw new IllegalArgumentException("Select at least one module to establish the student's programme.");
		}
		if (crns.stream().anyMatch(java.util.Objects::isNull) || new java.util.HashSet<>(crns).size() != crns.size()) {
			throw new IllegalArgumentException("Select each module only once.");
		}
		if (repository.countRegistrations(studentId) > 0 && !confirmed) {
			throw new IllegalArgumentException("Confirm that the existing registrations will be replaced.");
		}
		requireOfferingsIn(programmeId, yearNumber, crns);
		ProgrammeYear year = repository.findYear(programmeId, yearNumber).orElseThrow();
		ProgrammeEnrollment enrollment = repository.findActiveEnrollment(studentId, programmeId)
				.orElseGet(() -> repository.insertEnrollment(new ProgrammeEnrollment(studentId, programmeId,
						year.getProgrammeYearId(), LocalDate.now())));
		repository.deleteRegistrationsExcept(studentId, List.of());
		for (Integer crn : crns) {
			AcademicOffering offering = repository.findOfferingByCrn(crn).orElseThrow();
			repository.insertRegistration(new AcademicRegistration(enrollment.getEnrollmentId(),
					offering.getOfferingId(), AcademicJpaRepository.timestamp()));
		}
		repository.setEnrolmentYear(studentId, programmeId, year.getProgrammeYearId());
	}

	/** Display/snapshot code of a programme year, e.g. KCLDC_Y1, derived from explicit structure. */
	public static String yearCode(String programmeId, int yearNumber) {
		return programmeId + "_Y" + yearNumber;
	}

	@Transactional(readOnly = true)
	public com.postponementsystem.dto.PagedResult<com.postponementsystem.dto.ProgrammeRow> programmePage(
			boolean archived, int page) {
		int size = com.postponementsystem.dto.PagedResult.PAGE_SIZE;
		long total = repository.countProgrammes(archived);
		int totalPages = (int) ((total + size - 1) / size);
		int safePage = totalPages == 0 ? 0 : Math.min(Math.max(0, page), totalPages - 1);
		return new com.postponementsystem.dto.PagedResult<>(
				repository.listProgrammes(archived, safePage * size, size), safePage, size, total);
	}

	@Transactional(readOnly = true)
	public List<OfferingView> allOfferings(boolean archived) {
		return repository.listOfferings(archived, 0, Integer.MAX_VALUE);
	}

	@Transactional(readOnly = true)
	public List<com.postponementsystem.dto.ProgrammeRow> allProgrammes(boolean archived) {
		return repository.listProgrammes(archived, 0, Integer.MAX_VALUE);
	}

	@Transactional(readOnly = true)
	public java.util.Optional<com.postponementsystem.dto.ProgrammeRow> programme(String programmeId) {
		return repository.programmeRow(programmeId);
	}

	/** Name, coordinator and duration can change; the code cannot and a programme can only gain years. */
	public void updateProgramme(String programmeId, String name, int numYears, String coordinatorId) {
		AcademicProgramme programme = repository.findProgramme(programmeId)
				.orElseThrow(() -> new IllegalArgumentException("Unknown programme " + programmeId));
		require(name, "programme name");
		if (numYears < programme.getNumYears() || numYears > 10) {
			throw new IllegalArgumentException("A programme can only be extended, up to 10 years");
		}
		String coordinator = coordinatorId == null || coordinatorId.isBlank() ? null : coordinatorId;
		if (coordinator != null && !repository.lecturerExists(coordinator)) {
			throw new IllegalArgumentException("Unknown coordinator " + coordinator);
		}
		for (int year = programme.getNumYears() + 1; year <= numYears; year++) {
			repository.insertYear(new ProgrammeYear(programmeId, year));
		}
		repository.updateProgramme(programmeId, name.trim(), numYears, coordinator);
	}

	/** Deletes an unused programme; one with offerings or enrolments is archived to keep its history. */
	public boolean removeProgramme(String programmeId) {
		requireProgramme(programmeId);
		if (repository.programmeInUse(programmeId)) {
			repository.setProgrammeArchived(programmeId, true);
			return true;
		}
		repository.deleteProgramme(programmeId);
		return false;
	}

	public void restoreProgramme(String programmeId) {
		requireProgramme(programmeId);
		repository.setProgrammeArchived(programmeId, false);
	}

	/** Every active offering of the programme grouped by its programme year, for the detail page. */
	@Transactional(readOnly = true)
	public List<OfferingView> activeOfferings(String programmeId, int numYears) {
		List<OfferingView> all = new java.util.ArrayList<>();
		for (int year = 1; year <= numYears; year++) {
			all.addAll(repository.activeOfferingsForProgrammeYear(programmeId, year));
		}
		return all;
	}

	private void requireProgramme(String programmeId) {
		if (repository.findProgramme(programmeId).isEmpty()) {
			throw new IllegalArgumentException("Unknown programme " + programmeId);
		}
	}

	private void requireAvailableProgramme(String programmeId) {
		AcademicProgramme programme = repository.findProgramme(programmeId)
				.orElseThrow(() -> new IllegalArgumentException("Unknown programme " + programmeId));
		if (programme.getArchivedAt() != null) {
			throw new IllegalArgumentException("The selected programme is archived.");
		}
	}

	private static void require(String value, String what) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException("The " + what + " is required");
		}
	}
}
