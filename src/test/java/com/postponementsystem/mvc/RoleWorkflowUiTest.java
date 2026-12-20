package com.postponementsystem.mvc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.time.Duration;
import java.util.List;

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
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.repository.PostponementDAO;
import com.postponementsystem.repository.ModuleDAO;
import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;

/**
 * Browser walk-through of the role-separated workflow: students submit and track, lecturers decide the
 * applications assigned to them, administrators manage assignments and records through the popups.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class, DbUnitTestExecutionListener.class })
@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
public class RoleWorkflowUiTest {

	private static final String FORM = new File("src/main/webapp/resources/form/Withdrawal_Form.pdf").getAbsolutePath();

	@Autowired
	PostponementDAO postponementDAO;
	@Autowired
	ModuleDAO moduleDAO;

	private WebDriver driver;
	private String baseUrl;

	@Before
	public void setUp() {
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

	private void login(String user) {
		driver.manage().deleteAllCookies();
		UiLogin.loginAs(driver, baseUrl, user);
	}

	private WebElement waitFor(By by) {
		return new WebDriverWait(driver, Duration.ofSeconds(30)).until(ExpectedConditions.visibilityOfElementLocated(by));
	}

	private void assertSingleBadge(String expected) {
		List<WebElement> badges = driver.findElements(By.cssSelector(".account-bar .role-badge"));
		assertEquals("exactly one role badge", 1, badges.size());
		assertEquals(expected, badges.get(0).getText().trim());
	}

	private void submitModulePostponement(String moduleName, String reason) {
		driver.get(baseUrl + "/admin/postponement/addModulePostponementPage1");
		driver.findElement(By.cssSelector("input[type='file']")).sendKeys(FORM);
		new Select(driver.findElement(By.id("crn"))).selectByVisibleText(moduleName);
		driver.findElement(By.id("reason")).sendKeys(reason);
		driver.findElement(By.xpath("//button[normalize-space()='Continue']")).click();
		confirmReview(moduleName, reason);
	}

	/** The review dialog must show what is about to be sent; the student then confirms. */
	private void confirmReview(String... expectedText) {
		waitFor(By.cssSelector("#reviewSubmission[open] [data-confirm-submit]"));
		String summary = driver.findElement(By.id("reviewSubmission")).getText();
		for (String text : expectedText) {
			assertTrue("Review dialog should show: " + text, summary.contains(text));
		}
		assertTrue(summary.contains("Withdrawal_Form.pdf"));
		driver.findElement(By.cssSelector("#reviewSubmission [data-confirm-submit]")).click();
	}

	@Test
	public void studentSubmitsLecturerDecidesStudentSeesTheOutcome() throws Exception {
		login("R0004444");
		assertSingleBadge("Student");
		assertEquals("Submit Postponement", driver.findElements(By.cssSelector(".site-nav a")).get(1).getText());
		submitModulePostponement("Cloud Application Frameworks", "Serious illness");
		waitFor(By.id("moduleApplicationsTable"));
		assertTrue(driver.findElement(By.id("moduleApplicationsTable")).getText().contains("Cloud Application Frameworks"));
		assertTrue(driver.findElement(By.id("moduleApplicationsTable")).getText().contains("Pending"));

		login("L001");
		assertSingleBadge("Lecturer");
		driver.get(baseUrl + "/lecturer/pending");
		assertTrue(driver.findElement(By.id("lecturerApplicationsTable")).getText().contains("Cloud Application Frameworks"));
		driver.findElement(By.linkText("Review")).click();
		assertTrue(driver.getPageSource().contains("Serious illness"));
		new Select(driver.findElement(By.id("approval"))).selectByVisibleText("Reject");
		driver.findElement(By.id("rejectionReason")).sendKeys("Form incomplete");
		driver.findElement(By.xpath("//button[normalize-space()='Submit decision']")).click();
		waitFor(By.cssSelector(".notice"));
		assertTrue(driver.findElement(By.cssSelector(".notice")).getText().contains("has been recorded"));

		Postponement decided = postponementDAO.listPostponementsByStudent("R0004444").get(0);
		assertEquals("Rejected", decided.getApproval());
		assertEquals("L001", decided.getDecisionLecturerId());
		assertTrue(decided.getDecisionAt() != null);

		driver.get(baseUrl + "/lecturer/processed");
		assertTrue(driver.findElement(By.id("lecturerApplicationsTable")).getText().contains("Rejected"));

		login("R0004444");
		driver.get(baseUrl + "/student/applications");
		String row = driver.findElement(By.id("moduleApplicationsTable")).getText();
		assertTrue(row.contains("Rejected"));
		assertTrue(row.contains("Form incomplete"));
		driver.findElement(By.linkText("View details")).click();
		assertTrue(driver.findElement(By.cssSelector(".progress-steps")).getText().contains("Lecturer decision: Rejected"));
	}

	@Test
	public void programmePostponementIsOneGroupedApplicationRoutedToEachModuleLecturer() throws Exception {
		login("R0020934");
		driver.get(baseUrl + "/admin/postponement/addProgrammePostponementPage1");
		driver.findElement(By.cssSelector("input[type='file']")).sendKeys(FORM);
		driver.findElement(By.id("reason")).sendKeys("Moving abroad");
		driver.findElement(By.xpath("//button[normalize-space()='Continue']")).click();
		confirmReview("Moving abroad");
		waitFor(By.id("programmeApplicationsTable"));
		List<WebElement> rows = driver.findElements(By.cssSelector("#programmeApplicationsTable tbody tr"));
		assertEquals("one grouped application, not one row per module", 1, rows.size());
		int groupId = postponementDAO.listPostponementsByStudent("R0020934").get(0).getGroupId();

		driver.findElement(By.linkText("View details")).click();
		List<WebElement> moduleRows = driver.findElements(By.cssSelector("#moduleDecisionsTable tbody tr"));
		assertEquals(2, moduleRows.size());
		String decisions = driver.findElement(By.id("moduleDecisionsTable")).getText();
		assertTrue(decisions.contains("Mary Griffin"));
		assertTrue(decisions.contains("John Murphy"));

		login("L002"); // programme coordinator and lecturer of one of the two modules
		driver.get(baseUrl + "/lecturer/pending");
		assertEquals(1, driver.findElements(By.cssSelector("#lecturerApplicationsTable tbody tr")).size());
		assertEquals(1, driver.findElements(By.cssSelector("#oversightTable tbody tr")).size());
		driver.get(baseUrl + "/lecturer/applications/group/" + groupId);
		assertEquals(2, driver.findElements(By.cssSelector("#moduleDecisionsTable tbody tr")).size());

		login("L003"); // neither coordinator nor module lecturer
		driver.get(baseUrl + "/lecturer/applications/group/" + groupId);
		assertFalse(driver.getPageSource().contains("moduleDecisionsTable"));
	}

	@Test
	public void missingAssignmentBlocksSubmissionAndAdministratorCorrectsIt() throws Exception {
		login("ADMIN");
		assertSingleBadge("Administrator");
		driver.get(baseUrl + "/admin/assignments");
		WebElement moduleRow = driver.findElement(By.xpath(
				"//table[@id='moduleAssignmentsTable']/tbody/tr[td[2][contains(text(),'Cloud Application Frameworks')]]"));
		moduleRow.findElement(By.xpath(".//button[normalize-space()='Delete']")).click();
		driver.findElement(By.cssSelector("#removeModuleAssignment button[type='submit']")).click();
		waitFor(By.cssSelector(".notice-warning"));
		assertTrue(driver.findElement(By.cssSelector(".notice-warning")).getText().contains("Assignments are missing"));

		login("R0004444");
		submitModulePostponement("Cloud Application Frameworks", "Illness");
		waitFor(By.cssSelector(".notice"));
		assertTrue(driver.findElement(By.cssSelector(".notice")).getText().contains("administrator must configure"));
		assertEquals(0, postponementDAO.listPostponementsByStudent("R0004444").size());

		login("ADMIN");
		driver.get(baseUrl + "/admin/assignments");
		driver.findElement(By.xpath(
				"//table[@id='moduleAssignmentsTable']/tbody/tr[td[2][contains(text(),'Cloud Application Frameworks')]]"
						+ "//button[normalize-space()='Edit']")).click();
		new Select(driver.findElement(By.cssSelector("#editModuleAssignment select[name='lecturerId']")))
				.selectByVisibleText("David Johnson");
		driver.findElement(By.cssSelector("#editModuleAssignment button[type='submit']")).click();
		waitFor(By.id("moduleAssignmentsTable"));
		assertEquals("L003", moduleDAO.getModuleByCrn(24248).getLectId());

		login("R0004444");
		submitModulePostponement("Cloud Application Frameworks", "Illness");
		waitFor(By.id("moduleApplicationsTable"));
		assertEquals("L003", postponementDAO.listPostponementsByStudent("R0004444").get(0).getLectId());
	}

	@Test
	public void administratorReassignsAndViewsHistoryInPopupsAndOthersAreDenied() throws Exception {
		int id = postponementDAO.createModulePostponementGetId("R0020934", "COMP8038", 23317);

		login("ADMIN");
		driver.get(baseUrl + "/admin/postponement/listall");
		driver.findElement(By.xpath("//table[@id='myTable']/tbody/tr[1]//button[normalize-space()='View']")).click();
		waitFor(By.cssSelector("#viewPostponement .detail-list"));
		assertTrue(driver.findElement(By.id("viewPostponement")).getText().contains("History"));
		driver.findElement(By.cssSelector("#viewPostponement [data-close-dialog]")).click();

		driver.findElement(By.xpath("//table[@id='myTable']/tbody/tr[1]//button[normalize-space()='Reassign']")).click();
		new Select(driver.findElement(By.id("reassignLecturer"))).selectByVisibleText("David Johnson");
		driver.findElement(By.id("reassignReason")).sendKeys("Lecturer on leave");
		driver.findElement(By.cssSelector("#reassignPostponement button[type='submit']")).click();
		waitFor(By.id("myTable"));
		assertEquals("L003", postponementDAO.getPostponement(id).getLectId());

		driver.findElement(By.xpath("//table[@id='myTable']/tbody/tr[1]//button[normalize-space()='Delete']")).click();
		driver.findElement(By.cssSelector("#deletePostponement button[type='submit']")).click();
		waitFor(By.cssSelector(".notice"));
		assertTrue(driver.findElement(By.cssSelector(".notice")).getText().contains("archived"));
		assertEquals("the record is archived, never physically deleted", 1, postponementDAO.listPostponements().size());

		for (String user : new String[] { "R0004444", "L001" }) {
			login(user);
			driver.get(baseUrl + "/admin/assignments");
			assertFalse(user + " must not reach assignment settings", driver.getPageSource().contains("Programme assignments"));
			driver.get(baseUrl + "/admin/users");
			assertFalse(user + " must not reach user management", driver.getPageSource().contains("User accounts and roles"));
		}
	}
}
