package com.postponementsystem.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.sql.DataSource;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.PostponementHistory;
import com.postponementsystem.domain.ProgrammeApplication;
import com.postponementsystem.exceptions.AssignmentMissingException;
import com.postponementsystem.exceptions.InvalidPostponementStateException;
import com.postponementsystem.exceptions.RecordInUseException;
import com.postponementsystem.service.AssignmentService;
import com.postponementsystem.service.PostponementService;
import com.postponementsystem.service.LecturerService;
import com.postponementsystem.service.StudentService;
import com.postponementsystem.service.UserAccountService;
import com.postponementsystem.repository.PaymentDAO;
import com.postponementsystem.domain.Payment;
import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;

/**
 * Lecturer assignment routing, programme application grouping, application tracking, administrative
 * reassignment/archival and the server-side permission checks of the service layer.
 *
 * Seed data: student R0020934 (Jean) is registered for COMP8038 (CRN 23317, lecturer L001) and
 * COMP8016 (CRN 22780, lecturer L002) on programme KCLDC_Y4, whose coordinator is L002.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:test-repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class, DbUnitTestExecutionListener.class })
@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
public class AssignmentRoutingTest {

	private static final String JEAN = "R0020934";
	private static final String BILL = "R0004444";
	private static final byte[] DOCUMENT = "%PDF-1.4\n%%EOF".getBytes();

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	@Autowired
	private DataSource dataSource;
	@Autowired
	private PostponementService postponements;
	@Autowired
	private AssignmentService assignments;
	@Autowired
	private StudentService students;
	@Autowired
	private LecturerService lecturers;
	@Autowired
	private com.postponementsystem.service.ModuleService modules;
	@Autowired
	private com.postponementsystem.service.ProgrammeService programmes;
	@Autowired
	private UserAccountService users;
	@Autowired
	private PaymentDAO payments;

	private JdbcTemplate jdbc;

	@Before
	public void cleanTrackingTables() {
		jdbc = new JdbcTemplate(dataSource);
		jdbc.update("delete from refunds");
		jdbc.update("delete from payment_attempts");
		jdbc.update("delete from stripe_webhook_events");
		jdbc.update("delete from payments");
		jdbc.update("delete from postponement_history");
		jdbc.update("delete from programme_application");
		jdbc.update("delete from postponements");
		login(JEAN, "ROLE_USER");
	}

	private void markModulePaid(int id) {
		Payment payment = payments.findByApplication("MODULE", id);
		payments.markPaymentSucceeded(payment, "pi_test_module_" + id);
	}

	private void markProgrammePaid(int groupId) {
		Payment payment = payments.findByApplication("PROGRAMME", groupId);
		payments.markPaymentSucceeded(payment, "pi_test_programme_" + groupId);
	}

	@After
	public void clearAuthentication() {
		SecurityContextHolder.clearContext();
	}

	private void login(String name, String... roles) {
		SecurityContextHolder.getContext().setAuthentication(
				new UsernamePasswordAuthenticationToken(name, "n/a", AuthorityUtils.createAuthorityList(roles)));
	}

	private Path uploads() throws Exception {
		return temporaryFolder.newFolder().toPath();
	}

	// ----- Automatic routing -----

	@Test
	public void modulePostponementIsRoutedToTheModuleLecturerAndPersistsTheReason() throws Exception {
		int id = postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Family illness", DOCUMENT, uploads());

		Postponement postponement = postponements.getPostponementForViewer(id);
		assertEquals("L001", postponement.getLectId());
		assertEquals("Family illness", postponement.getReason());
		assertEquals("KCLDC_Y4", postponement.getProgrammeId());
		assertEquals("MODULE", postponement.getApplicationType());
		assertNull(postponement.getGroupId());
		assertNotNull(postponement.getSubmittedAt());
		assertNotNull("The document receipt is recorded only after the upload succeeded",
				postponement.getDocumentReceivedAt());
		assertNull(postponement.getDecisionAt());
	}

	@Test
	public void programmePostponementIsGroupedAndEachModuleGoesToItsOwnLecturer() throws Exception {
		Path directory = uploads();
		ArrayList<Integer> ids = postponements.submitProgrammePostponement(JEAN, "KCLDC_Y4", "Moving abroad",
				DOCUMENT, directory);

		assertEquals(2, ids.size());
		Set<String> lecturersUsed = new HashSet<String>();
		Set<Integer> groups = new HashSet<Integer>();
		for (Integer id : ids) {
			Postponement postponement = postponements.getPostponementForViewer(id);
			lecturersUsed.add(postponement.getLectId());
			groups.add(postponement.getGroupId());
			assertEquals("PROGRAMME", postponement.getApplicationType());
			assertTrue(Files.exists(directory.resolve(id + ".pdf")));
		}
		assertEquals(new HashSet<String>(Arrays.asList("L001", "L002")), lecturersUsed);
		assertEquals("All module records belong to one programme application", 1, groups.size());

		ProgrammeApplication application = postponements.getProgrammeApplicationForViewer(groups.iterator().next());
		assertEquals("L002", application.getCoordinatorId());
		assertEquals(2, application.getModules().size());
		assertEquals("Pending", application.getOverallStatus());
		assertNotNull(application.getDocumentReceivedAt());
		assertEquals(1, postponements.listProgrammeApplicationsByStudent(JEAN).size());
	}

	@Test
	public void missingModuleAssignmentPreventsSubmissionAndCreatesNothing() throws Exception {
		jdbc.update("update modules set Lect_ID = null where CRN = 23317");
		Path directory = uploads();
		try {
			postponements.submitProgrammePostponement(JEAN, "KCLDC_Y4", "Reason", DOCUMENT, directory);
			fail("A programme postponement with an unassigned module must not be submitted");
		} catch (AssignmentMissingException expected) {
			assertTrue(expected.getMessage().contains("administrator"));
		}
		assertEquals(0, (int) jdbc.queryForObject("select count(*) from postponements", Integer.class));
		assertEquals(0, (int) jdbc.queryForObject("select count(*) from programme_application", Integer.class));
		try (java.util.stream.Stream<Path> files = Files.list(directory)) {
			assertEquals("No orphan documents", 0, files.count());
		}
		try {
			postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, directory);
			fail("A module postponement without an assigned lecturer must not be submitted");
		} catch (AssignmentMissingException expected) {
			// expected
		}
	}

	@Test
	public void missingProgrammeCoordinatorPreventsProgrammePostponement() throws Exception {
		jdbc.update("update programme set Coord_ID = null where Programme_ID = 'KCLDC_Y4'");
		try {
			postponements.submitProgrammePostponement(JEAN, "KCLDC_Y4", "Reason", DOCUMENT, uploads());
			fail("A programme without a coordinator must not accept a programme postponement");
		} catch (AssignmentMissingException expected) {
			// expected
		}
		assertEquals(0, (int) jdbc.queryForObject("select count(*) from programme_application", Integer.class));
	}

	@Test
	public void reasonIsRequiredForStudentSubmissions() throws Exception {
		try {
			postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "   ", DOCUMENT, uploads());
			fail("A blank reason must be rejected");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("reason"));
		}
	}

	@Test
	public void applicationLimitsAreEnforced() throws Exception {
		for (int i = 0; i < 3; i++) {
			jdbc.update("insert into postponements (Student_ID, Lect_ID, Programme_ID, Module_ID, Application_Type) "
					+ "values (?, 'L001', 'KCLDC_Y4', ?, 'MODULE')", JEAN, "OTHER" + i);
		}
		try {
			postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
			fail("A fourth module postponement must be rejected");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("maximum of 3"));
		}

		jdbc.update("delete from postponements");
		postponements.submitProgrammePostponement(JEAN, "KCLDC_Y4", "Reason", DOCUMENT, uploads());
		jdbc.update("update postponements set Approved = 'True'");
		try {
			postponements.submitProgrammePostponement(JEAN, "KCLDC_Y4", "Reason", DOCUMENT, uploads());
			fail("A second programme postponement must be rejected");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("Only 1 programme postponement"));
		}
	}

	@Test
	public void studentCanOnlyRegisterModulesHeIsRegisteredFor() throws Exception {
		try {
			postponements.submitModulePostponement(BILL, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
			fail("A module the student is not registered for must be rejected");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("not registered"));
		}
	}

	// ----- Assignments do not silently move existing applications -----

	@Test
	public void changingAnAssignmentDoesNotChangeExistingApplications() throws Exception {
		int existing = postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());

		login("ADMIN", "ROLE_ADMIN");
		assignments.assignModuleLecturer(23317, "L003");

		assertEquals("L001", postponements.getPostponementForViewer(existing).getLectId());
		assertEquals("L003", assignments.getModuleAssignment(23317).getLecturerId());

		login(JEAN, "ROLE_USER");
		postponements.withdrawPostponement(existing);
		int fresh = postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Again", DOCUMENT, uploads());
		assertEquals("New applications use the current assignment", "L003",
				postponements.getPostponementForViewer(fresh).getLectId());
	}

	@Test
	public void assignmentsCanBeCreatedChangedAndRemovedByAnAdministratorOnly() {
		login("ADMIN", "ROLE_ADMIN");
		assignments.removeProgrammeAssignment("KCLDC");
		assertFalse(assignments.getProgrammeAssignment("KCLDC").isAssigned());
		assignments.assignProgrammeCoordinator("KCLDC", "L003");
		assertEquals("David Johnson", assignments.getProgrammeAssignment("KCLDC").getCoordinatorName());
		assertEquals(1, assignments.listModuleAssignments("KCLDC").stream()
				.filter(a -> a.getCrnNumber() == 22780).count());
		assignments.removeModuleAssignment(22780);
		assertFalse(assignments.getModuleAssignment(22780).isAssigned());
		try {
			assignments.assignModuleLecturer(22780, "NOPE");
			fail("An unknown lecturer must be rejected");
		} catch (IllegalArgumentException expected) {
			// expected
		}

		login("L001", "ROLE_LECTURER");
		try {
			assignments.assignModuleLecturer(22780, "L001");
			fail("Lecturers cannot modify assignments");
		} catch (AccessDeniedException expected) {
			// expected
		}
		login(JEAN, "ROLE_USER");
		try {
			assignments.listProgrammeAssignments();
			fail("Students cannot view assignment settings");
		} catch (AccessDeniedException expected) {
			// expected
		}
	}

	// ----- Decisions, tracking and history -----

	@Test
	public void decisionRecordsLecturerDateAndCannotBeRepeated() throws Exception {
		int id = postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
		markModulePaid(id);

		login("L001", "ROLE_LECTURER");
		assertEquals(1, postponements.listPendingPostponementDetailsByLecturer("L001").size());
		postponements.decidePostponement(id, "L001", "Rejected", "Evidence missing");

		Postponement decided = postponements.getPostponementForViewer(id);
		assertEquals("Rejected", decided.getApproval());
		assertEquals("L001", decided.getDecisionLecturerId());
		assertNotNull(decided.getDecisionAt());
		assertEquals("Evidence missing", decided.getRejectionReason());
		assertEquals(0, postponements.listPendingPostponementDetailsByLecturer("L001").size());
		assertEquals(1, postponements.listProcessedPostponementDetailsByLecturer("L001").size());
		try {
			postponements.decidePostponement(id, "L001", "True");
			fail("A processed application cannot be decided again");
		} catch (InvalidPostponementStateException expected) {
			// expected
		}
		List<PostponementHistory> history = postponements.listHistory(id);
		assertEquals(Arrays.asList(PostponementHistory.SUBMITTED, PostponementHistory.DOCUMENT_RECEIVED,
				PostponementHistory.DECIDED), eventTypes(history));
	}

	@Test
	public void coordinatorSeesTheGroupButCannotDecideOtherLecturersModules() throws Exception {
		ArrayList<Integer> ids = postponements.submitProgrammePostponement(JEAN, "KCLDC_Y4", "Reason", DOCUMENT, uploads());
		markProgrammePaid(postponements.getPostponementForViewer(ids.get(0)).getGroupId());
		int groupId = postponements.getPostponementForViewer(ids.get(0)).getGroupId();

		login("L002", "ROLE_LECTURER"); // programme coordinator and lecturer of CRN 22780 only
		assertEquals(1, postponements.listProgrammeApplicationsByCoordinator("L002").size());
		assertEquals(2, postponements.getProgrammeApplicationForViewer(groupId).getModules().size());
		assertEquals("Only the module assigned to the coordinator is routed to them", 1,
				postponements.listPendingPostponementDetailsByLecturer("L002").size());
		int otherLecturersModule = 0;
		for (Integer id : ids) {
			if ("L001".equals(postponements.getPostponementForViewer(id).getLectId())) {
				otherLecturersModule = id;
			}
		}
		try {
			postponements.decidePostponement(otherLecturersModule, "L002", "True");
			fail("The coordinator may not decide another lecturer's module");
		} catch (InvalidPostponementStateException expected) {
			// expected
		}

		login("L003", "ROLE_LECTURER");
		try {
			postponements.getProgrammeApplicationForViewer(groupId);
			fail("A lecturer who is not the coordinator cannot see the grouped application");
		} catch (AccessDeniedException expected) {
			// expected
		}
		try {
			postponements.getPostponementForViewer(otherLecturersModule);
			fail("Lecturers cannot open applications assigned to someone else");
		} catch (AccessDeniedException expected) {
			// expected
		}
		try {
			postponements.listPendingPostponementDetailsByLecturer("L001");
			fail("Lecturers cannot list another lecturer's applications");
		} catch (AccessDeniedException expected) {
			// expected
		}
	}

	@Test
	public void programmeStatusReflectsTheActualModuleDecisions() throws Exception {
		ArrayList<Integer> ids = postponements.submitProgrammePostponement(JEAN, "KCLDC_Y4", "Reason", DOCUMENT, uploads());
		markProgrammePaid(postponements.getPostponementForViewer(ids.get(0)).getGroupId());
		int groupId = postponements.getPostponementForViewer(ids.get(0)).getGroupId();

		login("L001", "ROLE_LECTURER");
		postponements.decidePostponement(postponements.listPendingPostponementDetailsByLecturer("L001").get(0).getPosId(),
				"L001", "True");
		login(JEAN, "ROLE_USER");
		ProgrammeApplication partial = postponements.getProgrammeApplicationForViewer(groupId);
		assertEquals("In progress", partial.getOverallStatus());
		assertEquals(1, partial.getApprovedCount());
		assertEquals(1, partial.getPendingCount());

		login("L002", "ROLE_LECTURER");
		postponements.decidePostponement(postponements.listPendingPostponementDetailsByLecturer("L002").get(0).getPosId(),
				"L002", "Rejected", "No evidence");
		login(JEAN, "ROLE_USER");
		assertEquals("Decided (partly approved)", postponements.getProgrammeApplicationForViewer(groupId).getOverallStatus());
	}

	// ----- Student permissions -----

	@Test
	public void studentsSeeAndWithdrawOnlyTheirOwnPendingApplications() throws Exception {
		int id = postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
		markModulePaid(id);

		login(BILL, "ROLE_USER");
		assertEquals(0, postponements.listPostponementDetailsByStudent(BILL).size());
		try {
			postponements.listPostponementDetailsByStudent(JEAN);
			fail("Students cannot list another student's applications");
		} catch (AccessDeniedException expected) {
			// expected
		}
		try {
			postponements.getPostponementForViewer(id);
			fail("Students cannot open another student's application");
		} catch (AccessDeniedException expected) {
			// expected
		}
		try {
			postponements.withdrawPostponement(id);
			fail("Students cannot withdraw another student's application");
		} catch (AccessDeniedException expected) {
			// expected
		}

		login("L001", "ROLE_LECTURER");
		postponements.decidePostponement(id, "L001", "True");
		login(JEAN, "ROLE_USER");
		try {
			postponements.withdrawPostponement(id);
			fail("A decided application cannot be withdrawn");
		} catch (InvalidPostponementStateException expected) {
			// expected
		}
	}

	@Test
	public void withdrawingAProgrammeApplicationKeepsDecidedModulesAndHistory() throws Exception {
		ArrayList<Integer> ids = postponements.submitProgrammePostponement(JEAN, "KCLDC_Y4", "Reason", DOCUMENT, uploads());
		markProgrammePaid(postponements.getPostponementForViewer(ids.get(0)).getGroupId());
		int groupId = postponements.getPostponementForViewer(ids.get(0)).getGroupId();
		login("L001", "ROLE_LECTURER");
		postponements.decidePostponement(postponements.listPendingPostponementDetailsByLecturer("L001").get(0).getPosId(),
				"L001", "True");

		login(JEAN, "ROLE_USER");
		postponements.withdrawProgrammeApplication(groupId);
		ProgrammeApplication application = postponements.getProgrammeApplicationForViewer(groupId);
		assertEquals(1, application.getApprovedCount());
		assertEquals(1, application.getWithdrawnCount());
		assertEquals(0, application.getPendingCount());
	}

	// ----- Administrator management -----

	@Test
	public void reassignmentRecordsHistoryAndNeverErasesTheDecision() throws Exception {
		int id = postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
		markModulePaid(id);
		login("L001", "ROLE_LECTURER");
		postponements.decidePostponement(id, "L001", "True");

		login("L001", "ROLE_LECTURER");
		try {
			postponements.reassignPostponement(id, "L003", "Not allowed");
			fail("Lecturers cannot reassign applications");
		} catch (AccessDeniedException expected) {
			// expected
		}

		login("ADMIN", "ROLE_ADMIN");
		try {
			postponements.reassignPostponement(id, "L003", " ");
			fail("A reason is mandatory");
		} catch (IllegalArgumentException expected) {
			// expected
		}
		postponements.reassignPostponement(id, "L003", "Lecturer on leave");

		Postponement after = postponements.getPostponementForViewer(id);
		assertEquals("L003", after.getLectId());
		assertEquals("True", after.getApproval());
		assertEquals("L001", after.getDecisionLecturerId());
		assertNotNull(after.getDecisionAt());

		PostponementHistory entry = postponements.listHistory(id).get(postponements.listHistory(id).size() - 1);
		assertEquals(PostponementHistory.REASSIGNED, entry.getEventType());
		assertEquals("ADMIN", entry.getActor());
		assertTrue(entry.getPreviousValue().contains("L001"));
		assertTrue(entry.getNewValue().contains("L003"));
		assertEquals("Lecturer on leave", entry.getReason());
		assertNotNull(entry.getCreatedAt());
	}

	@Test
	public void correctingADecisionRequiresAReasonAndKeepsThePreviousDecisionInHistory() throws Exception {
		int id = postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
		markModulePaid(id);
		login("L001", "ROLE_LECTURER");
		postponements.decidePostponement(id, "L001", "Rejected", "Wrong form");

		login("ADMIN", "ROLE_ADMIN");
		try {
			postponements.correctPostponement(id, "Reason", "True", null, "");
			fail("Changing a decision needs a correction reason");
		} catch (IllegalArgumentException expected) {
			// expected
		}
		postponements.correctPostponement(id, "Reason", "True", null, "Form re-submitted in person");

		assertEquals("True", postponements.getPostponementForViewer(id).getApproval());
		PostponementHistory entry = postponements.listHistory(id).get(postponements.listHistory(id).size() - 1);
		assertEquals(PostponementHistory.CORRECTED, entry.getEventType());
		assertTrue(entry.getPreviousValue().startsWith("Rejected"));
		assertTrue(entry.getNewValue().startsWith("Approved"));
		assertEquals("Form re-submitted in person", entry.getReason());
	}

	@Test
	public void deletingAPostponementArchivesItAndPreservesHistory() throws Exception {
		int id = postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
		markModulePaid(id);
		login("L001", "ROLE_LECTURER");
		postponements.decidePostponement(id, "L001", "True");

		login("ADMIN", "ROLE_ADMIN");
		postponements.archivePostponement(id, "Duplicate record");
		assertEquals(1, (int) jdbc.queryForObject("select count(*) from postponements where Pos_ID = ?", Integer.class, id));
		assertEquals(0, postponements.listPostponementDetails(false).size());
		assertEquals(1, postponements.listPostponementDetails(true).size());
		assertTrue(postponements.getPostponementDetail(id).isArchived());

		login(JEAN, "ROLE_USER");
		assertEquals(0, postponements.listPostponementDetailsByStudent(JEAN).size());
		login("L001", "ROLE_LECTURER");
		assertEquals(0, postponements.listProcessedPostponementDetailsByLecturer("L001").size());

		login("ADMIN", "ROLE_ADMIN");
		postponements.restorePostponement(id);
		assertEquals(1, postponements.listPostponementDetails(false).size());
		List<String> events = eventTypes(postponements.listHistory(id));
		assertTrue(events.contains(PostponementHistory.ARCHIVED));
		assertTrue(events.contains(PostponementHistory.RESTORED));
		assertTrue(events.contains(PostponementHistory.DECIDED));
	}

	@Test
	public void lecturersAndStudentsCannotManagePostponementRecords() throws Exception {
		int id = postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
		for (String role : new String[] { "ROLE_USER", "ROLE_LECTURER" }) {
			login("L001", role);
			try {
				postponements.archivePostponement(id, "x");
				fail("Only administrators may delete postponements");
			} catch (AccessDeniedException expected) {
				// expected
			}
			try {
				postponements.correctPostponement(id, "Changed", null, null, null);
				fail("Only administrators may edit postponements");
			} catch (AccessDeniedException expected) {
				// expected
			}
			try {
				postponements.createAdministrativePostponement(JEAN, null, 23317, false, null, "x");
				fail("Only administrators may create postponements administratively");
			} catch (AccessDeniedException expected) {
				// expected
			}
			try {
				postponements.listPostponementDetails(true);
				fail("Only administrators may list all postponements");
			} catch (AccessDeniedException expected) {
				// expected
			}
		}
	}

	@Test
	public void administratorCanCreateAnAdministrativePostponementThatIsRoutedAutomatically() {
		login("ADMIN", "ROLE_ADMIN");
		ArrayList<Integer> ids = postponements.createAdministrativePostponement(JEAN, null, 22780, false, null, "Phone request");
		assertEquals(1, ids.size());
		assertEquals("L002", postponements.getPostponementDetail(ids.get(0)).getLectId());
		assertEquals(PostponementHistory.CREATED_BY_ADMIN,
				postponements.listHistory(ids.get(0)).get(postponements.listHistory(ids.get(0)).size() - 1).getEventType());
	}

	@Test
	public void administratorCannotCreatePendingModuleOrProgrammeDuplicates() throws Exception {
		postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
		login("ADMIN", "ROLE_ADMIN");

		try {
			postponements.createAdministrativePostponement(JEAN, null, 23317, false, null, "Duplicate");
			fail("A pending module duplicate must be refused");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("pending module postponement"));
		}
		try {
			postponements.createAdministrativePostponement(JEAN, null, 0, true, "KCLDC_Y4", "Duplicate");
			fail("A pending programme duplicate must be refused");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("pending programme postponement"));
		}
		assertEquals(1, (int) jdbc.queryForObject("select count(*) from postponements", Integer.class));
	}

	// ----- Records referenced by postponements cannot be hard deleted -----

	@Test
	public void recordsWithPostponementHistoryCannotBeDeleted() throws Exception {
		postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
		login("ADMIN", "ROLE_ADMIN");
		try {
			students.deleteStudent(JEAN);
			fail("A student with postponements must not be deleted");
		} catch (RecordInUseException expected) {
			// expected
		}
		try {
			lecturers.deleteLecturer("L001");
			fail("A lecturer referenced by postponements must not be deleted");
		} catch (RecordInUseException expected) {
			// expected
		}
		students.deleteStudent(BILL);
		lecturers.deleteLecturer("L003");
		assertEquals(1, (int) jdbc.queryForObject("select count(*) from postponements", Integer.class));
	}

	@Test
	public void recordsReferencedByPostponementsAreArchivedAndCanBeRestored() throws Exception {
		postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
		login("ADMIN", "ROLE_ADMIN");

		assertTrue(students.removeStudent(JEAN));
		assertEquals(1, students.listArchivedStudents().size());
		assertFalse(students.listStudents().stream().anyMatch(s -> JEAN.equals(s.getStudentId())));
		students.restoreStudent(JEAN);
		assertTrue(students.listStudents().stream().anyMatch(s -> JEAN.equals(s.getStudentId())));

		assertTrue(lecturers.removeLecturer("L001"));
		assertEquals(1, lecturers.listArchivedLecturers().size());
		assertEquals("An archived lecturer no longer holds assignments", 0,
				(int) jdbc.queryForObject("select count(*) from modules where Lect_ID = 'L001'", Integer.class));
		lecturers.restoreLecturer("L001");
		assertEquals(0, lecturers.listArchivedLecturers().size());

		assertTrue(modules.removeModule("COMP8038", 23317));
		assertEquals(1, modules.listArchivedModules().size());
		modules.restoreModule("COMP8038", 23317);
		assertEquals(0, modules.listArchivedModules().size());

		assertTrue(programmes.removeProgramme("KCLDC_Y4"));
		assertEquals(1, programmes.listArchivedProgrammes().size());
		programmes.restoreProgramme("KCLDC_Y4");
		assertEquals(0, programmes.listArchivedProgrammes().size());

		assertFalse("A record with no postponements is deleted outright", students.removeStudent(BILL));
		assertEquals(0, students.listArchivedStudents().size());
	}

	@Test
	public void notificationsGoOnlyToModuleLecturersOnceEachWithTheirOwnModules() throws Exception {
		ArrayList<Integer> ids = postponements.submitProgrammePostponement(JEAN, "KCLDC_Y4", "Reason", DOCUMENT, uploads());
		List<com.postponementsystem.domain.LecturerNotification> notifications = postponements.listLecturerNotifications(ids);
		assertEquals("One email per lecturer", 2, notifications.size());
		for (com.postponementsystem.domain.LecturerNotification notification : notifications) {
			assertEquals("PROGRAMME", notification.getApplicationType());
			assertEquals("KCLDC_Y4", notification.getProgrammeId());
			assertEquals(JEAN, notification.getStudentId());
			assertNotNull(notification.getSubmittedAt());
			assertEquals("Each lecturer is told only about their own module", 1, notification.getModuleNames().size());
		}

		// L003 coordinates nothing relevant here: only module lecturers are ever notified
		jdbc.update("update programme set Coord_ID = 'L003' where Programme_ID = 'KCLDC_Y4'");
		for (com.postponementsystem.domain.LecturerNotification notification : postponements.listLecturerNotifications(ids)) {
			assertFalse("L003".equals(notification.getLecturer().getLectId()));
		}
	}

	@Test
	public void confirmingTheSameApplicationTwiceDoesNotCreateADuplicate() throws Exception {
		postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
		try {
			postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
			fail("A second confirmation of the same module must be refused");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("already exists"));
		}
		assertEquals(1, (int) jdbc.queryForObject("select count(*) from postponements", Integer.class));
	}

	@Test
	public void rejectedAndWithdrawnApplicationsDoNotCountTowardsTheLimits() throws Exception {
		for (int i = 0; i < 3; i++) {
			jdbc.update("insert into postponements (Student_ID, Lect_ID, Programme_ID, Module_ID, Application_Type, Approved) "
					+ "values (?, 'L001', 'KCLDC_Y4', ?, 'MODULE', ?)", JEAN, "OTHER" + i,
					i == 0 ? "Rejected" : "Withdrawn");
		}
		jdbc.update("insert into postponements (Student_ID, Lect_ID, Programme_ID, Module_ID, Application_Type, Approved) "
				+ "values (?, 'L001', 'KCLDC_Y4', 'OTHER9', 'MODULE', 'Rejected')", JEAN);
		postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
	}

	@Test
	public void rejectionRequiresAReasonInTheServiceAndOnlyAdministratorsCanDeleteRawRecords() throws Exception {
		int id = postponements.submitModulePostponement(JEAN, "COMP8038", 23317, "Reason", DOCUMENT, uploads());
		markModulePaid(id);
		login("L001", "ROLE_LECTURER");
		try {
			postponements.decidePostponement(id, "L001", "Rejected", " ");
			fail("A rejection without a reason must be refused");
		} catch (InvalidPostponementStateException expected) {
			assertTrue(expected.getMessage().contains("reason"));
		}
		assertEquals("False", postponements.getPostponementForViewer(id).getApproval());
		try {
			postponements.deletePostponementById(id);
			fail("Only administrators may hard delete postponements");
		} catch (AccessDeniedException expected) {
			// expected
		}
	}

	@Test
	public void assignmentsApplyToTheWholeProgrammeFamily() {
		login("ADMIN", "ROLE_ADMIN");
		jdbc.update("insert into programme (Programme_ID, Num_Years, Coord_ID, Prog_Year) values ('KCLDC_Y5', 5, 'L001', 5)");
		assertTrue("Year rows with different coordinators are reported as mixed",
				assignments.getProgrammeAssignment("KCLDC").isMixed());
		assignments.assignProgrammeCoordinator("KCLDC", "L003");
		assertEquals(2, (int) jdbc.queryForObject(
				"select count(*) from programme where Programme_ID in ('KCLDC_Y4', 'KCLDC_Y5') and Coord_ID = 'L003'", Integer.class));
		assertFalse(assignments.getProgrammeAssignment("KCLDC").isMixed());
		assertEquals(2, assignments.getProgrammeAssignment("KCLDC").getYearCount());
	}

	@Test
	public void administratorCanReassignTheCoordinatorOfAGroupedApplication() throws Exception {
		ArrayList<Integer> ids = postponements.submitProgrammePostponement(JEAN, "KCLDC_Y4", "Reason", DOCUMENT, uploads());
		int groupId = postponements.getPostponementForViewer(ids.get(0)).getGroupId();

		login("L002", "ROLE_LECTURER");
		try {
			postponements.reassignProgrammeCoordinator(groupId, "L003", "x");
			fail("Only administrators may reassign oversight");
		} catch (AccessDeniedException expected) {
			// expected
		}
		login("ADMIN", "ROLE_ADMIN");
		try {
			postponements.reassignProgrammeCoordinator(groupId, "L003", " ");
			fail("A reason is required");
		} catch (IllegalArgumentException expected) {
			// expected
		}
		postponements.reassignProgrammeCoordinator(groupId, "L003", "Coordinator on leave");
		assertEquals("L003", postponements.getProgrammeApplicationForViewer(groupId).getCoordinatorId());
		assertEquals("The module lecturers are unchanged", new HashSet<String>(Arrays.asList("L001", "L002")),
				new HashSet<String>(Arrays.asList(postponements.getPostponementForViewer(ids.get(0)).getLectId(),
						postponements.getPostponementForViewer(ids.get(1)).getLectId())));
		List<PostponementHistory> history = postponements.listHistory(ids.get(0));
		assertEquals(PostponementHistory.REASSIGNED, history.get(history.size() - 1).getEventType());
	}

	@Test
	public void deletingALecturerUnassignsInsteadOfDeletingModulesAndProgrammes() {
		login("ADMIN", "ROLE_ADMIN");
		lecturers.deleteLecturer("L002");
		assertEquals(2, (int) jdbc.queryForObject("select count(*) from modules where Lect_ID is null", Integer.class));
		assertEquals(4, (int) jdbc.queryForObject("select count(*) from modules", Integer.class));
		assertNull(jdbc.queryForObject("select Coord_ID from programme where Programme_ID = 'KCLDC_Y4'", String.class));
	}

	// ----- User accounts -----

	@Test
	public void userAccountManagementIsRestrictedAndKeepsAnAdministrator() {
		login(JEAN, "ROLE_USER");
		try {
			users.listUsers();
			fail("Students cannot manage accounts");
		} catch (AccessDeniedException expected) {
			// expected
		}

		login("ADMIN", "ROLE_ADMIN");
		users.createUser("NEWUSER", "secret1", true, Arrays.asList("ROLE_LECTURER"));
		assertEquals("Lecturer", users.listUsers().stream().filter(u -> u.getUsername().equals("NEWUSER"))
				.findFirst().get().getRoleLabel());
		int newId = users.listUsers().stream().filter(u -> u.getUsername().equals("NEWUSER")).findFirst().get().getUserId();
		users.updateUser(newId, "NEWUSER", "", true, Arrays.asList("ROLE_USER", "ROLE_LECTURER"));
		assertEquals("Lecturer", users.getUser(newId).getRoleLabel());
		users.deleteUser(newId);

		int adminId = users.listUsers().stream().filter(u -> u.getUsername().equals("ADMIN")).findFirst().get().getUserId();
		try {
			users.deleteUser(adminId);
			fail("An administrator cannot delete their own account");
		} catch (IllegalArgumentException expected) {
			// expected
		}
		try {
			users.updateUser(adminId, "ADMIN", "", true, Arrays.asList("ROLE_USER"));
			fail("An administrator cannot remove their own administrator role");
		} catch (IllegalArgumentException expected) {
			// expected
		}
		try {
			users.createUser("BAD", "x", true, Arrays.asList("ROLE_USER"));
			fail("A short password must be rejected");
		} catch (IllegalArgumentException expected) {
			// expected
		}
		try {
			users.createUser("BAD2", "secret1", true, Arrays.asList("ROLE_SUPER"));
			fail("An unknown role must be rejected");
		} catch (IllegalArgumentException expected) {
			// expected
		}
	}

	private List<String> eventTypes(List<PostponementHistory> history) {
		List<String> types = new ArrayList<String>();
		for (PostponementHistory entry : history) {
			types.add(entry.getEventType());
		}
		return types;
	}
}
