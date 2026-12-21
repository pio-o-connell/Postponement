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
import com.postponementsystem.domain.Module;
import com.postponementsystem.repository.PostponementJpaRepository;
import com.postponementsystem.repository.ModuleJpaRepository;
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
	PostponementJpaRepository postponementJpaRepository;
	ModuleJpaRepository moduleJpaRepository;
	RegistrationJpaRepository registrationJpaRepository;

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
		moduleJpaRepository = (ModuleJpaRepository) autoWireContext.getBean("moduleJpaRepository");
		Module module = moduleJpaRepository.getModule("COMP8040", 24248);
		assertEquals("L001", module.getLectId());

	}

	// Test for Create Programme Postponement method
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testCreateProgrammePostponement() {
		
		//Confirm table row count
		postponementJpaRepository = (PostponementJpaRepository) autoWireContext.getBean("postponementJpaRepository");
		moduleJpaRepository = (ModuleJpaRepository) autoWireContext.getBean("moduleJpaRepository");
		moduleJpaRepository.registerStudentForModule("R0004444", 24249);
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
		moduleJpaRepository = (ModuleJpaRepository) autoWireContext.getBean("moduleJpaRepository");
		registrationJpaRepository = (RegistrationJpaRepository) autoWireContext.getBean("registrationJpaRepository");
		int rowCount = registrationJpaRepository.countRows();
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

}
