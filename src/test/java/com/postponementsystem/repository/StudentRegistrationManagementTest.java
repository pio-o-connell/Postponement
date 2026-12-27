package com.postponementsystem.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.transaction.support.TransactionTemplate;

import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;
import com.postponementsystem.domain.Module;
import com.postponementsystem.domain.Registration;
import com.postponementsystem.service.ModuleService;
import com.postponementsystem.service.StudentService;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration("classpath:test-repository-context.xml")
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class, DbUnitTestExecutionListener.class })
@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
public class StudentRegistrationManagementTest {
	@Autowired
	private ModuleService modules;
	@Autowired
	private StudentService studentService;
	@Autowired
	private ModuleDAO moduleDAO;
	@Autowired
	private ProgrammeDAO programmes;
	@Autowired
	private StudentDAO students;
	@Autowired
	private PostponementDAO postponements;
	@Autowired
	private DataSource dataSource;
	@Autowired
	private TransactionTemplate txTemplate;

	@Test
	public void listsCurrentRegistrationsAndOnlyActiveOfferingsForSelectedProgramme() {
		List<Registration> registrations = modules.listStudentRegistrations("R0004444");
		assertEquals(1, registrations.size());
		assertEquals("KCMSD_Y5", registrations.get(0).getProgrammeId());
		assertEquals(24248, registrations.get(0).getCrnNumber());
		assertEquals(Set.of(24248, 24249), crns(modules.listActiveModulesByProgramme("KCMSD_Y5")));
		assertEquals(Set.of(22780, 23317), crns(modules.listActiveModulesByProgramme("KCLDC_Y4")));

		moduleDAO.setModuleArchived("COMP8016", 24249, true);
		assertEquals(Set.of(24248), crns(modules.listActiveModulesByProgramme("KCMSD_Y5")));
		programmes.setProgrammeArchived("KCLDC_Y4", true);
		assertTrue(modules.listActiveModulesByProgramme("KCLDC_Y4").isEmpty());
	}

	@Test
	public void assignsAndReplacesRegistrationsUsingOfferingProgramme() {
		students.createStudent("R0009999", "New", "Student", "new@example.test");
		modules.replaceStudentRegistrations("R0009999", "KCMSD_Y5", List.of(24248, 24249), false);
		assertRegistrations("R0009999", "KCMSD_Y5", Set.of(24248, 24249));

		modules.replaceStudentRegistrations("R0009999", "KCLDC_Y4", List.of(22780, 23317), true);
		assertRegistrations("R0009999", "KCLDC_Y4", Set.of(22780, 23317));
		assertRegistrations("R0004444", "KCMSD_Y5", Set.of(24248));
	}

	@Test
	public void createsStudentAndRegistrationsTogetherOrRollsBackBoth() {
		studentService.createStudentWithRegistrations("R0009999", "New", "Student", "new@example.test",
				"KCLDC_Y4", List.of(22780, 23317));
		assertEquals("New", students.getStudent("R0009999").getFirstName());
		assertRegistrations("R0009999", "KCLDC_Y4", Set.of(22780, 23317));

		assertThrows(IllegalArgumentException.class, () -> studentService.createStudentWithRegistrations(
				"R0009998", "New", "Student", "new@example.test", "KCMSD_Y5", List.of(22780)));
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		assertEquals(Integer.valueOf(0), jdbc.queryForObject("select count(*) from student where Student_ID = ?",
				Integer.class, "R0009998"));
	}

	@Test
	public void rejectsInvalidSelectionsAndRequiresConfirmationWithoutChangingRegistrations() {
		assertThrows(IllegalArgumentException.class,
				() -> modules.replaceStudentRegistrations("missing", "KCMSD_Y5", List.of(24248), true));
		assertThrows(IllegalArgumentException.class,
				() -> modules.replaceStudentRegistrations("R0004444", "missing", List.of(24248), true));
		IllegalArgumentException empty = assertThrows(IllegalArgumentException.class,
				() -> modules.replaceStudentRegistrations("R0004444", "KCMSD_Y5", List.of(), true));
		assertTrue(empty.getMessage().contains("at least one module"));
		assertThrows(IllegalArgumentException.class,
				() -> modules.replaceStudentRegistrations("R0004444", "KCMSD_Y5", List.of(24248, 24248), true));
		assertThrows(IllegalArgumentException.class,
				() -> modules.replaceStudentRegistrations("R0004444", "KCMSD_Y5", List.of(24248, 22780), true));
		assertThrows(IllegalArgumentException.class,
				() -> modules.replaceStudentRegistrations("R0004444", "KCMSD_Y5", List.of(99999), true));
		assertThrows(IllegalArgumentException.class,
				() -> modules.replaceStudentRegistrations("R0004444", "KCLDC_Y4", List.of(22780), false));
		assertRegistrations("R0004444", "KCMSD_Y5", Set.of(24248));
	}

	@Test
	public void rejectsArchivedProgrammeAndModule() {
		moduleDAO.setModuleArchived("COMP8016", 24249, true);
		assertThrows(IllegalArgumentException.class,
				() -> modules.replaceStudentRegistrations("R0004444", "KCMSD_Y5", List.of(24248, 24249), true));
		programmes.setProgrammeArchived("KCLDC_Y4", true);
		assertThrows(IllegalArgumentException.class,
				() -> modules.replaceStudentRegistrations("R0004444", "KCLDC_Y4", List.of(22780), true));
		assertRegistrations("R0004444", "KCMSD_Y5", Set.of(24248));
	}

	@Test
	public void rollsBackAReplacementWhenTheTransactionFails() {
		assertThrows(IllegalStateException.class, () -> txTemplate.executeWithoutResult(status -> {
			modules.replaceStudentRegistrations("R0004444", "KCLDC_Y4", List.of(22780, 23317), true);
			throw new IllegalStateException("Simulated failure after replacement");
		}));
		assertRegistrations("R0004444", "KCMSD_Y5", Set.of(24248));
	}

	@Test
	public void changingRegistrationPreservesExistingApplicationAndHistory() {
		int id = postponements.createModulePostponementGetId("R0004444", "COMP8040", 24248);
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		jdbc.update("insert into postponement_history (Pos_ID, Event_Type, Actor, Previous_Value, New_Value, Created_At) "
				+ "values (?, 'DECIDED', 'L001', 'pending', 'approved', CURRENT_TIMESTAMP)", id);
		Map<String, Object> applicationBefore = jdbc.queryForMap("select * from postponements where Pos_ID = ?", id);
		List<Map<String, Object>> historyBefore = jdbc.queryForList(
				"select * from postponement_history where Pos_ID = ? order by History_ID", id);
		assertFalse(historyBefore.isEmpty());

		modules.replaceStudentRegistrations("R0004444", "KCLDC_Y4", List.of(22780), true);

		assertRegistrations("R0004444", "KCLDC_Y4", Set.of(22780));
		assertEquals(applicationBefore, jdbc.queryForMap("select * from postponements where Pos_ID = ?", id));
		assertEquals(historyBefore, jdbc.queryForList(
				"select * from postponement_history where Pos_ID = ? order by History_ID", id));
	}

	private void assertRegistrations(String student, String programme, Set<Integer> expected) {
		List<Registration> registrations = modules.listStudentRegistrations(student);
		assertEquals(expected, registrations.stream().map(Registration::getCrnNumber).collect(Collectors.toSet()));
		assertEquals(expected.size(), registrations.size());
		assertTrue(registrations.stream().allMatch(registration -> programme.equals(registration.getProgrammeId())));
	}

	private Set<Integer> crns(List<Module> offerings) {
		return offerings.stream().map(Module::getCrnNumber).collect(Collectors.toSet());
	}
}
