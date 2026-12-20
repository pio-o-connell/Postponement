package com.postponementsystem.repository;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.Module;
import com.postponementsystem.repository.PostponementJdbcDaoSupport;
import com.postponementsystem.repository.ModuleJdbcDaoSupport;
import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:test-repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class,
		DbUnitTestExecutionListener.class })
public class PostponementJdbcDaoSupportTest {

	@Autowired
	ApplicationContext autoWireContext;
	@Autowired
	DataSource dataSource;
	PostponementJdbcDaoSupport postponementJdbcDaoSupport;
	ModuleJdbcDaoSupport moduleJdbcDaoSupport;
	RegistrationJdbcDaoSupport registrationJdbcDaoSupport;

	// Test for Create Module Postponement method
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testCreateModulePostponement() {
		
		//Confirm table row count
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		postponementJdbcDaoSupport.createModulePostponement("R0004444", "COMP8040",24248);
		int rowCount = postponementJdbcDaoSupport.countRows();
		assertEquals(1, rowCount);

		// Confirm correct lecturer Id
		moduleJdbcDaoSupport = (ModuleJdbcDaoSupport) autoWireContext.getBean("moduleJdbcDaoSupport");
		Module module = moduleJdbcDaoSupport.getModule("COMP8040", 24248);
		assertEquals("L001", module.getLectId());

	}

	// Test for Create Programme Postponement method
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testCreateProgrammePostponement() {
		
		//Confirm table row count
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		moduleJdbcDaoSupport = (ModuleJdbcDaoSupport) autoWireContext.getBean("moduleJdbcDaoSupport");
		moduleJdbcDaoSupport.registerStudentForModule("R0004444", 24249);
		postponementJdbcDaoSupport.createProgrammePostponement("R0004444", "KCMSD_Y5");
		int rowCount = postponementJdbcDaoSupport.countRows();
		assertEquals(2, rowCount);

		// Confirm correct Module Codes;
		List<Postponement> studentPostponements = postponementJdbcDaoSupport.listPostponementsByStudent("R0004444");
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
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		postponementJdbcDaoSupport.createProgrammePostponement("R0020934", "KCLDC_Y4");
		List<Postponement> postponements = postponementJdbcDaoSupport.listPostponements();
		assertEquals(postponements.size(), 2);
		int rowCount = postponementJdbcDaoSupport.countRows();
		assertEquals(2, rowCount);

	}

	// Test for List Postponements corresponding to a Student
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testListStudentPostponements() {
		
		//Confrim List size and ProgrammeId
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		postponementJdbcDaoSupport.createProgrammePostponement("R0020934", "KCLDC_Y4");
		List<Postponement> postponements = postponementJdbcDaoSupport.listPostponementsByStudent("R0020934");
		assertEquals(postponements.size(), 2);
		assertEquals(postponements.get(0).getProgrammeId(), "KCLDC_Y4");
	}

	// Test for approving a student's Module Postponement
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testApproveModulePostponement() {

		// Test that the entries now contain "True" instead of "False"
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		postponementJdbcDaoSupport.createProgrammePostponement("R0020934", "KCLDC_Y4");
		postponementJdbcDaoSupport.approveModulePostponement("R0020934", "COMP8038");
		postponementJdbcDaoSupport.approveModulePostponement("R0020934", "COMP8016");
		List<Postponement> postponements = postponementJdbcDaoSupport.listPostponementsByStudent("R0020934");
		assertTrue("True".equalsIgnoreCase(postponements.get(0).getApproval()));
		assertTrue("True".equalsIgnoreCase(postponements.get(1).getApproval()));

		 /*Test that the entires have been deleted from the student's
		 registration
		moduleJdbcDaoSupport = (ModuleJdbcDaoSupport) autoWireContext.getBean("moduleJdbcDaoSupport");
		registrationJdbcDaoSupport = (RegistrationJdbcDaoSupport) autoWireContext.getBean("registrationJdbcDaoSupport");
		int rowCount = registrationJdbcDaoSupport.countRows();
		assertEquals(1, rowCount);*/

	}

	// Test for approving a student's Programme Postponement
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testApproveProgrammePostponement() {

		// Test that the entries now contain "True" instead of "False"
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		postponementJdbcDaoSupport.createProgrammePostponement("R0020934", "KCLDC_Y4");
		postponementJdbcDaoSupport.approveProgrammePostponement("R0020934", "KCLDC_Y4");
		List<Postponement> postponements = postponementJdbcDaoSupport.listPostponementsByStudent("R0020934");
		assertTrue("True".equalsIgnoreCase(postponements.get(0).getApproval()));
		assertTrue("True".equalsIgnoreCase(postponements.get(1).getApproval()));

		/*Test that the entires have been deleted from the student's
		registration*/
		moduleJdbcDaoSupport = (ModuleJdbcDaoSupport) autoWireContext.getBean("moduleJdbcDaoSupport");
		registrationJdbcDaoSupport = (RegistrationJdbcDaoSupport) autoWireContext.getBean("registrationJdbcDaoSupport");
		int rowCount = registrationJdbcDaoSupport.countRows();
		assertEquals(1, rowCount);
	}
	
	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testListPostponementsByProgramme() {
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		postponementJdbcDaoSupport.createProgrammePostponement("R0020934", "KCLDC_Y4");
		List<Postponement> postponementList = postponementJdbcDaoSupport.listPostponementsByProgramme("KCLDC_Y4");
		assertEquals(2, postponementList.size());
	}

	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testListUnapprovedPostponements() {
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		postponementJdbcDaoSupport.createProgrammePostponement("R0020934", "KCLDC_Y4");
		List<Postponement> postponementList = postponementJdbcDaoSupport.listPostponementsByProgramme("KCLDC_Y4");
		assertEquals(2, postponementList.size());
	}

	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testListUnapprovedPostponementsByProgramme() {
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		int id = postponementJdbcDaoSupport.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		postponementJdbcDaoSupport.approveModulePostponement("R0004444", "COMP8040");
		List<Postponement> postponementList = postponementJdbcDaoSupport.listPostponements();
		List<Postponement> unapprovedPostponementList = postponementJdbcDaoSupport.listUnapprovedPostponementsByProgramme("False", "KCMSD_Y5");
		
		assertEquals(unapprovedPostponementList.size(), postponementList.size()-1);
	}

	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testListUnapprovedPostponementsByProgrammeCoordinatorName() {
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		List<Postponement> unapprovedPostponementList = postponementJdbcDaoSupport.
				listUnapprovedPostponementsByProgrammeCoordinatorName("False", "Larkin");
		assertEquals(3, unapprovedPostponementList.size()+3);
	}

	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testListApprovedPostponementsByStudent() {
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		postponementJdbcDaoSupport.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		postponementJdbcDaoSupport.approveModulePostponement("R0004444", "COMP8040");
		List<Postponement> postponementList = postponementJdbcDaoSupport.listApprovedPostponementsByStudent("True", "R0012346");
		assertEquals(1, postponementList.size()+1);
	}
	
	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testDeletePostponementById() {
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		int id = postponementJdbcDaoSupport.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		int numBefore = postponementJdbcDaoSupport.countRows();
		postponementJdbcDaoSupport.deletePostponementById(id);
		int numAfter = postponementJdbcDaoSupport.countRows();
		
		assertEquals(numAfter, numBefore-1);
	}
	
	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testDeletePostponementsByStudentID() {
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		postponementJdbcDaoSupport.deletePostponementsByStudentID("R0020934");
		assertEquals(0, postponementJdbcDaoSupport.countRows());
	}
	
	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testDeletePostponementsByModuleID() {
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		postponementJdbcDaoSupport.createProgrammePostponement("R0020934", "KCLDC_Y4");
		postponementJdbcDaoSupport.deletePostponementsByModuleID("COMP8038");
		assertEquals(1, postponementJdbcDaoSupport.countRows());
	}
	
	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testCreatePostponementGetId() {
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		int id = postponementJdbcDaoSupport.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		assertEquals(1, postponementJdbcDaoSupport.countRows());
		assertEquals("R0004444", postponementJdbcDaoSupport.getPostponement(id).getStudentId());
		
		
	}

	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void testCreateModulePostponementGetId() {
		postponementJdbcDaoSupport = (PostponementJdbcDaoSupport) autoWireContext.getBean("postponementJdbcDaoSupport");
		int id = postponementJdbcDaoSupport.createModulePostponementGetId("R0004444", "COMP8040", 24248);
		assertEquals("R0004444", postponementJdbcDaoSupport.getPostponement(id).getStudentId());
	}

	@Test
	public void testGeneratedIdWhenDriverReturnsMultipleColumns() {
		Map<String, Object> row = new LinkedHashMap<String, Object>();
		row.put("pos_id", 42);
		row.put("student_id", "R0004444");
		List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
		rows.add(row);
		Integer id = ReflectionTestUtils.invokeMethod(new PostponementJdbcDaoSupport(dataSource),
				"generatedPostponementId", new GeneratedKeyHolder(rows));
		assertEquals(Integer.valueOf(42), id);
	}

	@Test(expected = IllegalStateException.class)
	public void testMissingGeneratedIdFailsClearly() {
		ReflectionTestUtils.invokeMethod(new PostponementJdbcDaoSupport(dataSource),
				"generatedPostponementId", new GeneratedKeyHolder());
	}

}
