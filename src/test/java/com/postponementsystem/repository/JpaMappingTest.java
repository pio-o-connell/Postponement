package com.postponementsystem.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import javax.sql.DataSource;

import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceContext;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;
import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.Student;
import com.postponementsystem.service.AcademicStructureService;

/**
 * Entity mappings, associations, identifier generation, exception translation and transaction behaviour of the
 * JPA/Hibernate persistence layer against the real (HSQLDB) schema.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:test-repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class, DbUnitTestExecutionListener.class })
@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
public class JpaMappingTest {

	@PersistenceContext
	private EntityManager em;
	@Autowired
	private PlatformTransactionManager transactionManager;
	@Autowired
	private DataSource dataSource;
	@Autowired
	private StudentDAO studentDAO;
	@Autowired
	private PostponementDAO postponementDAO;
	@Autowired
	private AcademicStructureService academic;

	private <T> T inTransaction(java.util.function.Supplier<T> work) {
		return new TransactionTemplate(transactionManager).execute(status -> work.get());
	}

	@Test
	public void academicOfferingsExposeProgrammeModuleSemesterCrnAndLecturer() {
		com.postponementsystem.dto.OfferingView offering = academic.offeringByCrn(24248);
		assertEquals("COMP8040", offering.moduleCode());
		assertEquals("KCMSD", offering.programmeCode());
		assertEquals(5, offering.yearNumber());
		assertEquals("2026/27", offering.academicYear());
		assertEquals(2, offering.semesterNumber());
		assertEquals("L001", offering.lecturerId());
		assertEquals("KCMSD_Y5", academic.studentProgrammeYear("R0004444"));
		assertEquals(1, academic.registeredOfferings("R0004444").size());
	}

	@Test
	public void postponementAssociationsAreReadOnlyViewsOfTheForeignKeyColumns() {
		int id = postponementDAO.createModulePostponementGetId("R0004444", "COMP8040", 24248);
		inTransaction(() -> {
			Postponement postponement = em.find(Postponement.class, id);
			assertEquals("Bill", postponement.getStudent().getFirstName());
			assertEquals("Griffin", postponement.getLecturer().getLastName());
			assertNull(postponement.getDecisionLecturer());
			assertEquals("False", postponement.getApproval());
			return null;
		});
	}

	@Test
	public void identityKeysAreGeneratedAndOptionalColumnsMapToTheirDefaults() {
		int first = postponementDAO.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		int second = postponementDAO.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		assertTrue(second > first);

		Postponement stored = postponementDAO.getPostponement(first);
		assertEquals(0, stored.getCrn());
		assertNull(stored.getGroupId());
		assertEquals("MODULE", stored.getApplicationType());
		assertEquals("False", stored.getApproval());
		assertNotNull(stored.getSubmittedAt());
		assertNull(new JdbcTemplate(dataSource).queryForObject("select CRN from postponements where Pos_ID = ?",
				Integer.class, first));
	}

	@Test
	public void offeringsAreFoundByCrnAndMissingCrnIsRejected() {
		assertEquals("L002", academic.offeringByCrn(22780).lecturerId());
		assertEquals(2, academic.offeringsForModuleCode("COMP8016").size());
		assertThrows(RuntimeException.class, () -> academic.offeringByCrn(1));
	}

	@Test
	public void archivedRecordsAreHiddenFromTheNormalLists() {
		studentDAO.setStudentArchived("R0004444", true);
		assertEquals(1, studentDAO.listStudents().size());
		assertEquals("R0004444", studentDAO.listArchivedStudents().get(0).getStudentId());
		assertNotNull(studentDAO.getStudent("R0004444").getArchivedAt());
		studentDAO.setStudentArchived("R0004444", false);
		assertEquals(2, studentDAO.listStudents().size());
	}

	@Test
	public void duplicateKeysAreTranslatedToDataIntegrityViolations() {
		assertThrows(DataIntegrityViolationException.class,
				() -> studentDAO.createStudent("R0004444", "Dup", "Licate", "dup@myCIT.ie"));
		assertEquals(2, studentDAO.countRows());
	}

	@Test
	public void rolledBackTransactionsLeaveNoRows() {
		new TransactionTemplate(transactionManager).execute(status -> {
			studentDAO.createStudent("R0099999", "Temp", "Student", "temp.student@myCIT.ie");
			assertEquals(3, studentDAO.countRows());
			status.setRollbackOnly();
			return null;
		});
		assertEquals(2, studentDAO.countRows());
		assertThrows(EmptyResultDataAccessException.class, () -> studentDAO.getStudent("R0099999"));
	}

	@Test
	public void aFailureInsideATransactionRollsBackEarlierWritesOfTheSameTransaction() {
		assertThrows(DataIntegrityViolationException.class, () -> new TransactionTemplate(transactionManager).execute(status -> {
			studentDAO.createStudent("R0099998", "Temp", "Student", "temp.student@myCIT.ie");
			studentDAO.createStudent("R0004444", "Dup", "Licate", "dup@myCIT.ie");
			return null;
		}));
		assertEquals(2, studentDAO.countRows());
	}

	@Test
	public void bulkUpdatesAreVisibleToLaterReadsInTheSameTransaction() {
		int id = postponementDAO.createModulePostponementGetId("R0004444", "COMP8040", 24248);
		inTransaction(() -> {
			assertTrue(postponementDAO.getPostponement(id).isPending());
			assertEquals(1, postponementDAO.updatePostponementStatusIfPending(id, "True", "L001", null, false));
			assertTrue(postponementDAO.getPostponement(id).isApproved());
			assertEquals(0, postponementDAO.updatePostponementStatusIfPending(id, "Rejected", "L001", "late", false));
			return null;
		});
		assertEquals("L001", postponementDAO.getPostponement(id).getDecisionLecturerId());
	}

	@Test
	public void reassignedLecturerCannotDecideUsingAnEarlierRead() {
		int id = postponementDAO.createModulePostponementGetId("R0004444", "COMP8040", 24248);
		assertEquals(1, postponementDAO.reassignPostponement(id, "L002",
				postponementDAO.getPostponement(id).getVersion()));
		assertEquals(0, postponementDAO.updatePostponementStatusIfPending(id, "True", "L001", null, false));
		assertTrue(postponementDAO.getPostponement(id).isPending());
		assertEquals(1, postponementDAO.updatePostponementStatusIfPending(id, "True", "L002", null, false));
	}

	@Test
	public void bulkUpdatesInvalidateStaleEntityAndAdministrativeChanges() {
		int id = postponementDAO.createModulePostponementGetId("R0004444", "COMP8040", 24248);
		Postponement stale = postponementDAO.getPostponement(id);
		assertEquals(1, postponementDAO.updatePostponementStatusIfPending(id, "True", "L001", null, false));
		assertEquals(0, postponementDAO.reassignPostponement(id, "L002", stale.getVersion()));
		stale.setReason("stale change");
		assertThrows(OptimisticLockException.class, () -> inTransaction(() -> {
			em.merge(stale);
			em.flush();
			return null;
		}));
		assertTrue(postponementDAO.getPostponement(id).isApproved());
	}

	@Test
	public void programmesAreCreatedWithYearsAndArchivedWithoutLosingRows() {
		academic.createProgramme("TESTP", "Test programme", 2, "L003");
		assertEquals(2, new JdbcTemplate(dataSource).queryForObject(
				"select count(*) from programme_year where Programme_ID = ?", Integer.class, "TESTP").intValue());
		assertEquals("L003", academic.programme("TESTP").orElseThrow().coordinatorId());
		academic.removeProgramme("TESTP");
		assertTrue(academic.allProgrammes(false).stream().noneMatch(p -> "TESTP".equals(p.code())));
	}

	@Test
	public void driveFileColumnIsNeverPartOfThePostponementEntity() {
		// Drive_File_ID exists only in the PostgreSQL schema; selecting it breaks every postponement query on MySQL.
		inTransaction(() -> {
			boolean mapped = em.getMetamodel().entity(Postponement.class).getAttributes().stream()
					.anyMatch(a -> a.getName().equalsIgnoreCase("driveFileId"));
			assertFalse(mapped);
			return null;
		});
		int id = postponementDAO.createModulePostponementGetId("R0004444", "COMP8040", 24248);
		postponementDAO.setDriveFileId(id, "drive-123");
		assertEquals("drive-123", postponementDAO.getDriveFileId(id));
		assertEquals(id, postponementDAO.getPostponementDetail(id).getPosId());
	}

	@Test
	public void lecturersAndStudentsAreMappedWithTheirOwnEmailColumns() {
		Lecturer lecturer = inTransaction(() -> em.find(Lecturer.class, "L001"));
		assertEquals("MaryGriff@myCIT.ie", lecturer.getEmail());
		Student student = studentDAO.getStudent("R0004444");
		assertEquals("billodonoghue17@myCIT.ie", student.getEmail());
		assertNull(lecturer.getArchivedAt());
	}
}
