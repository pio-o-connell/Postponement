package com.postponementsystem.mvc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import javax.sql.DataSource;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import com.postponementsystem.repository.PostponementDAO;
import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;

/**
 * Browser verification of the administrator functions that the other UI classes do not exercise: programme
 * coordinator assignments, archiving and restoring records that postponements refer to, user and role management,
 * grouped-application coordinator reassignment, and administrator decisions and overrides. Results are checked
 * both on screen and in the database.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class, DbUnitTestExecutionListener.class })
@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
public class AdminWorkflowUiTest {

	private static final String JEAN = "R0020934";

	@Autowired
	PostponementDAO postponementDAO;
	@Autowired
	DataSource dataSource;

	private JdbcTemplate jdbc;
	private WebDriver driver;
	private String baseUrl;

	@Before
	public void setUp() {
		jdbc = new JdbcTemplate(dataSource);
		driver = HeadlessChromeDriver.create();
		baseUrl = System.getProperty("postponement.ui.baseUrl", "http://localhost:8080/PostponementSystem")
				.replaceAll("/+$", "");
		driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(3));
	}

	@After
	public void tearDown() {
		if (driver != null) {
			driver.quit();
		}
	}

	// ----- helpers -----

	private void login(String user) {
		driver.manage().deleteAllCookies();
		UiLogin.loginAs(driver, baseUrl, user);
	}

	private WebElement waitFor(By by) {
		return new WebDriverWait(driver, Duration.ofSeconds(30)).until(ExpectedConditions.visibilityOfElementLocated(by));
	}

	private By row(String tableId, String text) {
		return By.xpath("//table[@id='" + tableId + "']/tbody/tr[contains(normalize-space(.),'" + text + "')]");
	}

	private void clickPill(By row, String label) {
		driver.findElement(row).findElement(By.xpath(".//button[normalize-space()='" + label + "']")).click();
	}

	/** Clicks a button and waits until the resulting navigation has replaced the page. */
	private void clickAndWait(By button) {
		WebElement page = driver.findElement(By.tagName("html"));
		driver.findElement(button).click();
		new WebDriverWait(driver, Duration.ofSeconds(30)).until(ExpectedConditions.stalenessOf(page));
	}

	private void submitDialog(String dialogId) {
		clickAndWait(By.cssSelector("#" + dialogId + " button[type='submit']"));
	}

	private int count(String sql, Object... args) {
		return jdbc.queryForObject(sql, Integer.class, args);
	}

	private String notice() {
		return driver.findElement(By.cssSelector(".notice")).getText();
	}

	private String coordinator(String programmeId) {
		return jdbc.queryForObject("select Coord_ID from programme where Programme_ID = ?", String.class, programmeId);
	}

	// ----- programme coordinator assignments -----

	@Test
	public void programmeCoordinatorCanBeViewedChangedRemovedAndAdded() {
		login("ADMIN");
		driver.get(baseUrl + "/admin/assignments");
		By kcldc = By.xpath("//table[@id='programmeAssignmentsTable']/tbody/tr[td[1][contains(normalize-space(.),'KCLDC')]]");
		assertEquals("L002", coordinator("KCLDC_Y4"));

		clickPill(kcldc, "View");
		waitFor(By.cssSelector("#viewProgrammeAssignment[open]"));
		assertTrue(driver.findElement(By.id("viewProgrammeAssignment")).getText().contains("John Murphy"));
		driver.findElement(By.cssSelector("#viewProgrammeAssignment [data-close-dialog]")).click();

		clickPill(kcldc, "Edit");
		new Select(waitFor(By.id("epaLecturer"))).selectByVisibleText("David Johnson");
		submitDialog("editProgrammeAssignment");
		assertEquals("L003", coordinator("KCLDC_Y4"));
		assertTrue(driver.findElement(kcldc).getText().contains("David Johnson"));

		clickPill(kcldc, "Delete");
		submitDialog("removeProgrammeAssignment");
		assertNull(coordinator("KCLDC_Y4"));
		assertTrue(driver.findElement(kcldc).getText().contains("Not assigned"));

		driver.findElement(By.xpath("//button[normalize-space()='Add New Programme Assignment']")).click();
		new Select(waitFor(By.id("apaProgramme"))).selectByVisibleText("KCLDC");
		new Select(driver.findElement(By.id("apaLecturer"))).selectByVisibleText("John Murphy");
		submitDialog("addProgrammeAssignment");
		assertEquals("L002", coordinator("KCLDC_Y4"));
		assertTrue(driver.findElement(kcldc).getText().contains("John Murphy"));
	}

	// ----- archiving and restoring records that postponements refer to -----

	private void archiveThenRestore(String listPath, String tableId, String rowText, String deleteDialog,
			String archivedSql, Object... args) {
		login("ADMIN");
		driver.get(baseUrl + listPath);
		clickPill(row(tableId, rowText), "Delete");
		submitDialog(deleteDialog);
		assertEquals("the record is archived, not deleted", 1, count(archivedSql + " and Archived_At is not null", args));
		assertTrue("The administrator is told it was archived: " + notice(), notice().contains("archived"));
		assertTrue("Archived records disappear from the active list", driver.findElements(row(tableId, rowText)).isEmpty());

		driver.findElement(By.linkText("Show archived")).click();
		waitFor(row(tableId, rowText));
		clickAndWait(By.xpath("//table[@id='" + tableId + "']/tbody/tr[contains(normalize-space(.),'" + rowText
				+ "')]//button[normalize-space()='Restore']"));
		assertEquals("the record is active again", 0, count(archivedSql + " and Archived_At is not null", args));
		driver.get(baseUrl + listPath);
		assertFalse("Restored records are listed again", driver.findElements(row(tableId, rowText)).isEmpty());
	}

	@Test
	public void studentWithPostponementsIsArchivedThenRestored() {
		postponementDAO.createModulePostponementGetId(JEAN, "COMP8038", 23317);
		archiveThenRestore("/admin/student/listall", "studentTable", JEAN, "deleteStudent",
				"select count(*) from student where Student_ID = ?", JEAN);
	}

	@Test
	public void lecturerWithPostponementsIsArchivedThenRestored() {
		postponementDAO.createModulePostponementGetId(JEAN, "COMP8038", 23317);
		archiveThenRestore("/admin/lecturer/listall", "lecturerTable", "L001", "deleteLecturer",
				"select count(*) from lecturer where Lect_ID = ?", "L001");
	}

	@Test
	public void moduleWithPostponementsIsArchivedThenRestored() {
		postponementDAO.createModulePostponementGetId(JEAN, "COMP8038", 23317);
		archiveThenRestore("/admin/module/listall", "myTable", "COMP8038", "deleteModule",
				"select count(*) from modules where Module_ID = ? and CRN = 23317", "COMP8038");
	}

	@Test
	public void programmeWithPostponementsIsArchivedThenRestored() {
		postponementDAO.createModulePostponementGetId(JEAN, "COMP8038", 23317);
		archiveThenRestore("/admin/programme/listall", "myTable", "KCLDC_Y4", "deleteProgramme",
				"select count(*) from programme where Programme_ID = ?", "KCLDC_Y4");
	}

	// ----- user and role management -----

	@Test
	public void administratorCreatesEditsAndDeletesAccountsAndCannotDeleteTheirOwn() {
		login("ADMIN");
		driver.get(baseUrl + "/admin/users");
		waitFor(By.id("usersTable"));

		driver.findElement(By.xpath("//button[normalize-space()='Add New User']")).click();
		waitFor(By.id("addUserName")).sendKeys("NEWLECT");
		driver.findElement(By.id("addUserPassword")).sendKeys("secret1");
		driver.findElement(By.cssSelector("#addUser input[name='roles'][value='ROLE_LECTURER']")).click();
		submitDialog("addUser");
		assertEquals(1, count("select count(*) from users where USERNAME = 'NEWLECT'"));
		assertEquals("ROLE_LECTURER", jdbc.queryForObject("select ur.AUTHORITY from user_roles ur "
				+ "join users u on u.USER_ID = ur.USER_ID where u.USERNAME = 'NEWLECT'", String.class));
		assertTrue(driver.findElement(row("usersTable", "NEWLECT")).getText().contains("Lecturer"));

		driver.manage().deleteAllCookies();
		driver.get(baseUrl + "/login");
		driver.findElement(By.name("j_username")).sendKeys("NEWLECT");
		driver.findElement(By.name("j_password")).sendKeys("secret1");
		driver.findElement(By.name("submit")).click();
		new WebDriverWait(driver, Duration.ofSeconds(15))
				.until(ExpectedConditions.not(ExpectedConditions.urlContains("/login")));
		assertEquals("The new account can sign in with its role", "Lecturer",
				driver.findElement(By.cssSelector(".account-bar .role-badge")).getText().trim());

		login("ADMIN");
		driver.get(baseUrl + "/admin/users");
		clickPill(row("usersTable", "NEWLECT"), "Edit");
		waitFor(By.id("editUserName"));
		driver.findElement(By.cssSelector("#editUser input[name='roles'][value='ROLE_LECTURER']")).click();
		driver.findElement(By.cssSelector("#editUser input[name='roles'][value='ROLE_USER']")).click();
		submitDialog("editUser");
		List<String> roles = jdbc.queryForList("select ur.AUTHORITY from user_roles ur "
				+ "join users u on u.USER_ID = ur.USER_ID where u.USERNAME = 'NEWLECT'", String.class);
		assertEquals(Arrays.asList("ROLE_USER"), roles);
		assertTrue(driver.findElement(row("usersTable", "NEWLECT")).getText().contains("Student"));

		clickPill(row("usersTable", "NEWLECT"), "Delete");
		submitDialog("deleteUser");
		assertEquals(0, count("select count(*) from users where USERNAME = 'NEWLECT'"));

		clickPill(row("usersTable", "ADMIN"), "Delete");
		submitDialog("deleteUser");
		assertEquals("An administrator cannot delete their own account", 1,
				count("select count(*) from users where USERNAME = 'ADMIN'"));
		assertTrue(notice().contains("could not be deleted"));
	}

	// ----- grouped application: coordinator reassignment -----

	@Test
	public void administratorReassignsTheCoordinatorOfAGroupedApplicationWithoutChangingModuleLecturers() {
		ArrayList<Integer> ids = postponementDAO.createProgrammePostponementGetId(JEAN, "KCLDC_Y4", "Moving abroad");
		int groupId = postponementDAO.getPostponement(ids.get(0)).getGroupId();
		assertEquals("L002", jdbc.queryForObject(
				"select Coordinator_ID from programme_application where Group_ID = ?", String.class, groupId));

		login("ADMIN");
		driver.get(baseUrl + "/admin/postponement/group/" + groupId);
		driver.findElement(By.xpath("//button[normalize-space()='Reassign oversight']")).click();
		new Select(waitFor(By.id("groupCoordinator"))).selectByVisibleText("David Johnson");
		driver.findElement(By.id("groupCoordinatorReason")).sendKeys("Coordinator on leave");
		submitDialog("reassignCoordinator");

		assertEquals("L003", jdbc.queryForObject(
				"select Coordinator_ID from programme_application where Group_ID = ?", String.class, groupId));
		assertEquals(new HashSet<String>(Arrays.asList("L001", "L002")), new HashSet<String>(jdbc.queryForList(
				"select Lect_ID from postponements where Group_ID = ?", String.class, groupId)));
		assertEquals("every module record gets a history entry", ids.size(), count(
				"select count(*) from postponement_history where Event_Type = 'REASSIGNED' and Reason = 'Coordinator on leave'"));
		assertTrue(notice().contains("reassigned"));
	}

	// ----- administrator decisions and overrides -----

	@Test
	public void administratorCanDecideAPendingApplicationAndOverrideADecisionOnlyWithAReason() {
		int id = postponementDAO.createModulePostponementGetId(JEAN, "COMP8038", 23317);

		login("ADMIN");
		driver.get(baseUrl + "/admin/postponement/modify/id/" + id);
		new Select(waitFor(By.id("approval"))).selectByVisibleText("Reject");
		driver.findElement(By.id("rejectionReason")).sendKeys("Documents not valid");
		clickAndWait(By.xpath("//button[normalize-space()='Submit decision']"));
		assertEquals("Rejected", postponementDAO.getPostponement(id).getApproval());
		assertEquals("Documents not valid", postponementDAO.getPostponement(id).getRejectionReason());
		assertEquals(1, count("select count(*) from postponement_history where Pos_ID = ? and Event_Type = 'DECIDED'", id));

		driver.get(baseUrl + "/admin/postponement/listall");
		By postponementRow = By.xpath("//table[@id='myTable']/tbody/tr[td[1][normalize-space(.)='" + id + "']]");
		clickPill(postponementRow, "Edit");
		new Select(waitFor(By.id("editPostponementApproval"))).selectByVisibleText("Approved");
		submitDialog("editPostponement");
		assertEquals("An override without a reason is refused", "Rejected", postponementDAO.getPostponement(id).getApproval());

		clickPill(postponementRow, "Edit");
		new Select(waitFor(By.id("editPostponementApproval"))).selectByVisibleText("Approved");
		driver.findElement(By.id("editPostponementCorrection")).sendKeys("Original form re-submitted in person");
		submitDialog("editPostponement");
		assertEquals("True", postponementDAO.getPostponement(id).getApproval());
		assertEquals("the override is recorded, never silent", 1, count(
				"select count(*) from postponement_history where Pos_ID = ? and Event_Type = 'CORRECTED' and Reason = ?",
				id, "Original form re-submitted in person"));
	}
}
