package com.postponementsystem.repository;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.sql.DataSource;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.ProgrammeApplication;
import com.postponementsystem.domain.Payment;
import com.postponementsystem.repository.PostponementJpaRepository;
import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:test-repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class,
		DbUnitTestExecutionListener.class })
public class PostponementJpaRepositoryTest {

	@Autowired
	ApplicationContext autoWireContext;
	@Autowired
	DataSource dataSource;
	@Autowired
	PaymentDAO paymentDAO;
	@Autowired
	com.postponementsystem.service.AcademicStructureService academic;
	PostponementJpaRepository postponementJpaRepository;

	// Test for Create Module Postponement method
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testCreateModulePostponement() {
		
		//Confirm table row count
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		postponementJpaRepository.createModulePostponement("R0004444", "COMP8040",24248);
		int rowCount = postponementJpaRepository.countRows();
		assertEquals(1, rowCount);

		// Confirm correct lecturer Id
		com.postponementsystem.dto.OfferingView offering = academic.offeringByCrn(24248);
		assertEquals("L001", offering.lecturerId());

	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void moduleSubmissionRejectsAnArchivedOffering() {
		postponementJpaRepository = autoWireContext.getBean(PostponementJpaRepository.class);
		assertTrue(academic.removeOffering(24248));
		try {
			assertThrows(IllegalArgumentException.class,
					() -> postponementJpaRepository.createModulePostponement("R0004444", "COMP8040", 24248));
			assertEquals(0, postponementJpaRepository.countRows());
		} finally {
			academic.restoreOffering(24248);
		}
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void submissionsRejectArchivedProgrammes() {
		postponementJpaRepository = autoWireContext.getBean(PostponementJpaRepository.class);
		assertTrue(academic.removeProgramme("KCMSD"));
		try {
			assertThrows(IllegalArgumentException.class,
					() -> postponementJpaRepository.createModulePostponement("R0004444", "COMP8040", 24248));
			assertThrows(IllegalArgumentException.class,
					() -> postponementJpaRepository.createProgrammePostponement("R0004444", "KCMSD_Y5"));
			assertEquals(0, postponementJpaRepository.countRows());
		} finally {
			academic.restoreProgramme("KCMSD");
		}
	}

	// Test for Create Programme Postponement method
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testCreateProgrammePostponement() {
		
		//Confirm table row count
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		academic.register("R0004444", "KCMSD", 24249);
		postponementJpaRepository.createProgrammePostponement("R0004444", "KCMSD_Y5");
		int rowCount = postponementJpaRepository.countRows();
		assertEquals(2, rowCount);

		// Confirm correct Module Codes;
		List<Postponement> studentPostponements = postponementJpaRepository.listPostponementsByStudent("R0004444");
		Set<String> moduleIds = new HashSet<String>();
		for (Postponement postponement : studentPostponements) {
			moduleIds.add(postponement.getModuleId());
		}
		assertEquals(new HashSet<String>(Arrays.asList("COMP8040", "COMP8016")), moduleIds);

	}

	// Test for List Postponements Methods
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testListPostponements() {
		
		//Confirm table row count
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		postponementJpaRepository.createProgrammePostponement("R0020934", "KCLDC_Y4");
		List<Postponement> postponements = postponementJpaRepository.listPostponements();
		assertEquals(postponements.size(), 2);
		int rowCount = postponementJpaRepository.countRows();
		assertEquals(2, rowCount);

	}

	// Test for List Postponements corresponding to a Student
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testListStudentPostponements() {
		
		//Confrim List size and ProgrammeId
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		postponementJpaRepository.createProgrammePostponement("R0020934", "KCLDC_Y4");
		List<Postponement> postponements = postponementJpaRepository.listPostponementsByStudent("R0020934");
		assertEquals(postponements.size(), 2);
		assertEquals(postponements.get(0).getProgrammeId(), "KCLDC_Y4");
	}

	// Test for approving a student's Module Postponement
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testApproveModulePostponement() {

		// Test that the entries now contain "True" instead of "False"
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		postponementJpaRepository.createProgrammePostponement("R0020934", "KCLDC_Y4");
		postponementJpaRepository.approveModulePostponement("R0020934", "COMP8038");
		postponementJpaRepository.approveModulePostponement("R0020934", "COMP8016");
		List<Postponement> postponements = postponementJpaRepository.listPostponementsByStudent("R0020934");
		assertTrue("True".equalsIgnoreCase(postponements.get(0).getApproval()));
		assertTrue("True".equalsIgnoreCase(postponements.get(1).getApproval()));

		 /*Test that the entires have been deleted from the student's
		 registration
		moduleJpaRepository = (ModuleJpaRepository) autoWireContext.getBean("moduleJpaRepository");
		registrationJpaRepository = (RegistrationJpaRepository) autoWireContext.getBean("registrationJpaRepository");
		int rowCount = registrationJpaRepository.countRows();
		assertEquals(1, rowCount);*/

	}

	// Test for approving a student's Programme Postponement
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testApproveProgrammePostponement() {

		// Test that the entries now contain "True" instead of "False"
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		postponementJpaRepository.createProgrammePostponement("R0020934", "KCLDC_Y4");
		postponementJpaRepository.approveProgrammePostponement("R0020934", "KCLDC_Y4");
		List<Postponement> postponements = postponementJpaRepository.listPostponementsByStudent("R0020934");
		assertTrue("True".equalsIgnoreCase(postponements.get(0).getApproval()));
		assertTrue("True".equalsIgnoreCase(postponements.get(1).getApproval()));

		/*Test that the entires have been deleted from the student's
		registration*/
		int rowCount = new org.springframework.jdbc.core.JdbcTemplate(dataSource)
				.queryForObject("select count(*) from module_registration", Integer.class);
		assertEquals(1, rowCount);
	}

	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testListPostponementsByProgramme() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		postponementJpaRepository.createProgrammePostponement("R0020934", "KCLDC_Y4");
		List<Postponement> postponementList = postponementJpaRepository.listPostponementsByProgramme("KCLDC_Y4");
		assertEquals(2, postponementList.size());
	}

	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testListUnapprovedPostponements() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		postponementJpaRepository.createProgrammePostponement("R0020934", "KCLDC_Y4");
		List<Postponement> postponementList = postponementJpaRepository.listPostponementsByProgramme("KCLDC_Y4");
		assertEquals(2, postponementList.size());
	}

	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testListUnapprovedPostponementsByProgramme() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		int id = postponementJpaRepository.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		postponementJpaRepository.approveModulePostponement("R0004444", "COMP8040");
		List<Postponement> postponementList = postponementJpaRepository.listPostponements();
		List<Postponement> unapprovedPostponementList = postponementJpaRepository.listUnapprovedPostponementsByProgramme("False", "KCMSD_Y5");
		
		assertEquals(unapprovedPostponementList.size(), postponementList.size()-1);
	}

	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testListUnapprovedPostponementsByProgrammeCoordinatorName() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		List<Postponement> unapprovedPostponementList = postponementJpaRepository.
				listUnapprovedPostponementsByProgrammeCoordinatorName("False", "Larkin");
		assertEquals(3, unapprovedPostponementList.size()+3);
	}

	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testListApprovedPostponementsByStudent() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		postponementJpaRepository.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		postponementJpaRepository.approveModulePostponement("R0004444", "COMP8040");
		List<Postponement> postponementList = postponementJpaRepository.listApprovedPostponementsByStudent("True", "R0012346");
		assertEquals(1, postponementList.size()+1);
	}
	
	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testDeletePostponementById() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		int id = postponementJpaRepository.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		int numBefore = postponementJpaRepository.countRows();
		postponementJpaRepository.deletePostponementById(id);
		int numAfter = postponementJpaRepository.countRows();
		
		assertEquals(numAfter, numBefore-1);
	}
	
	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testDeletePostponementsByStudentID() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		postponementJpaRepository.deletePostponementsByStudentID("R0020934");
		assertEquals(0, postponementJpaRepository.countRows());
	}
	
	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testDeletePostponementsByModuleID() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		postponementJpaRepository.createProgrammePostponement("R0020934", "KCLDC_Y4");
		postponementJpaRepository.deletePostponementsByModuleID("COMP8038");
		assertEquals(1, postponementJpaRepository.countRows());
	}
	
	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testCreatePostponementGetId() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		int id = postponementJpaRepository.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		assertEquals(1, postponementJpaRepository.countRows());
		assertEquals("R0004444", postponementJpaRepository.getPostponement(id).getStudentId());
		
		
	}

	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testCreateModulePostponementGetId() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		int id = postponementJpaRepository.createModulePostponementGetId("R0004444", "COMP8040", 24248);
		assertEquals("R0004444", postponementJpaRepository.getPostponement(id).getStudentId());
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testPaginatedPostponementsApplyArchiveAndLecturerFilters() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		int firstId = postponementJpaRepository.createPostponementGetId(
				"R0004444", "L001", "KCMSD_Y5", "COMP8040");
		int secondId = postponementJpaRepository.createPostponementGetId(
				"R0020934", "L001", "KCLDC_Y4", "COMP8038");
		Payment firstPayment = paymentDAO.createObligation("MODULE", firstId, "R0004444", 5000);
		Payment secondPayment = paymentDAO.createObligation("MODULE", secondId, "R0020934", 5000);
		paymentDAO.markPaymentSucceeded(firstPayment, "pi_test_" + firstId);
		paymentDAO.markPaymentSucceeded(secondPayment, "pi_test_" + secondId);

		assertEquals(2, postponementJpaRepository.countPostponementDetails(false));
		assertEquals(firstId, postponementJpaRepository.listPostponementDetails(false, 0, 1).get(0).getPosId());
		assertEquals(secondId, postponementJpaRepository.listPostponementDetails(false, 1, 1).get(0).getPosId());
		assertEquals(2, postponementJpaRepository.countPendingPostponementDetailsByLecturer("L001"));
		assertEquals(0, postponementJpaRepository.countPendingPostponementDetailsByLecturer("L002"));
		assertEquals(1, postponementJpaRepository.listPendingPostponementDetailsByLecturer("L001", 1, 1).size());
		assertEquals(1, postponementJpaRepository.countModuleApplicationsByStudent("R0004444"));
		assertEquals(1, postponementJpaRepository.countModuleApplicationsByStudent("R0020934"));
		assertEquals(0, postponementJpaRepository.countModuleApplicationsByStudent("R9999999"));

		postponementJpaRepository.approveModulePostponement("R0004444", "COMP8040");
		assertEquals(1, postponementJpaRepository.countPendingPostponementDetailsByLecturer("L001"));
		assertEquals(1, postponementJpaRepository.countProcessedPostponementDetailsByLecturer("L001"));
		assertEquals(1, postponementJpaRepository.listProcessedPostponementDetailsByLecturer("L001", 0, 1).size());

		postponementJpaRepository.archivePostponement(firstId, "ADMIN");
		assertEquals(1, postponementJpaRepository.countPostponementDetails(false));
		assertEquals(2, postponementJpaRepository.countPostponementDetails(true));
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testPaginatedProgrammeApplicationsLoadAggregatesWithoutModuleHistory() {
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		long countBefore = postponementJpaRepository.countProgrammeApplicationsByStudent("R0020934");
		postponementJpaRepository.createProgrammePostponement("R0020934", "KCLDC_Y4");

		List<ProgrammeApplication> studentPage =
				postponementJpaRepository.listProgrammeApplicationsByStudent("R0020934", 0, 100);
		List<ProgrammeApplication> coordinatorPage =
				postponementJpaRepository.listProgrammeApplicationsByCoordinator("L002", 0, 100);
		ProgrammeApplication createdApplication = studentPage.get(studentPage.size() - 1);

		assertEquals(countBefore + 1, postponementJpaRepository.countProgrammeApplicationsByStudent("R0020934"));
		assertEquals(coordinatorPage.size(), postponementJpaRepository.countProgrammeApplicationsByCoordinator("L002"));
		assertTrue(coordinatorPage.stream().anyMatch(
				application -> application.getGroupId() == createdApplication.getGroupId()));
		assertTrue(studentPage.stream().allMatch(application -> "R0020934".equals(application.getStudentId())));
		assertEquals(2, createdApplication.getModuleCount());
		assertEquals(2, createdApplication.getPendingCount());
		assertTrue(createdApplication.getModules().isEmpty());
		assertTrue(postponementJpaRepository.listProgrammeApplicationsByStudent(
				"R0020934", studentPage.size(), 1).isEmpty());
	}

}
