package com.postponementsystem.mvc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.Duration;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;
import com.postponementsystem.repository.PostponementDAO;

/**
 * Browser tests of the JavaScript that calls the REST API: lecturers load details and decide applications
 * in place (no page navigation), and students refresh the status of their applications in place.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class, DbUnitTestExecutionListener.class })
@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
public class AsyncApiUiTest {

	@Autowired
	PostponementDAO postponementDAO;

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
		try {
			return new WebDriverWait(driver, Duration.ofSeconds(30))
					.until(ExpectedConditions.visibilityOfElementLocated(by));
		} catch (TimeoutException failure) {
			Object notice = ((JavascriptExecutor) driver).executeScript(
					"return document.getElementById('apiNotice')?.textContent || '';");
			throw new AssertionError("Browser did not find " + by + "; browser log: "
					+ driver.manage().logs().get("browser").getAll() + "; notice: " + notice, failure);
		}
	}

	private int cloudApplicationFor(String student, String moduleId, int crn) {
		return postponementDAO.createModulePostponementGetId(student, moduleId, crn, "Serious illness", null);
	}

	private By lecturerRow(int id) {
		return By.cssSelector("#lecturerApplicationsTable tr[data-posting-id='" + id + "']");
	}

	@Test
	public void lecturerLoadsDetailsAndApprovesWithoutLeavingThePage() {
		int id = cloudApplicationFor("R0004444", "COMP8040", 24248);
		login("L001");
		driver.get(baseUrl + "/lecturer/pending");
		String page = driver.getCurrentUrl();

		waitFor(By.cssSelector("#lecturerApplicationsTable tr[data-posting-id='" + id + "'] [data-api-details]")).click();
		WebElement details = waitFor(By.cssSelector("tr[data-details-for='" + id + "']"));
		assertTrue(details.getText().contains("Serious illness"));
		driver.findElement(By.cssSelector("[data-api-details='" + id + "']")).click();
		assertTrue(driver.findElements(By.cssSelector("tr[data-details-for='" + id + "']")).isEmpty());

		driver.findElement(By.cssSelector("tr[data-posting-id='" + id + "'] [data-api-decision='APPROVED']")).click();
		new WebDriverWait(driver, Duration.ofSeconds(15)).until(ExpectedConditions.textToBePresentInElementLocated(
				By.cssSelector("tr[data-posting-id='" + id + "'] [data-status-cell]"), "Approved"));
		assertEquals("no page navigation took place", page, driver.getCurrentUrl());
		assertTrue(waitFor(By.id("apiNotice")).getText().contains("has been recorded"));
		assertTrue(driver.findElements(By.cssSelector("tr[data-posting-id='" + id + "'] [data-api-decision]")).isEmpty());
		assertEquals("True", postponementDAO.getPostponement(id).getApproval());
		assertEquals("L001", postponementDAO.getPostponement(id).getDecisionLecturerId());
	}

	@Test
	public void rejectingAsynchronouslyRequiresAReason() {
		int id = cloudApplicationFor("R0004444", "COMP8040", 24248);
		login("L001");
		driver.get(baseUrl + "/lecturer/pending");

		waitFor(By.cssSelector("tr[data-posting-id='" + id + "'] [data-api-decision='REJECTED']")).click();
		waitFor(By.id("rejectDialog"));
		driver.findElement(By.cssSelector("#rejectDialog button[type='submit']")).click();
		assertTrue(waitFor(By.cssSelector("#rejectDialog [data-error]")).getText().contains("reason is required"));
		assertEquals("False", postponementDAO.getPostponement(id).getApproval());

		driver.findElement(By.id("rejectReason")).sendKeys("Evidence is missing");
		driver.findElement(By.cssSelector("#rejectDialog button[type='submit']")).click();
		new WebDriverWait(driver, Duration.ofSeconds(15)).until(ExpectedConditions.textToBePresentInElementLocated(
				By.cssSelector("tr[data-posting-id='" + id + "'] [data-status-cell]"), "Rejected"));
		assertEquals("Rejected", postponementDAO.getPostponement(id).getApproval());
		assertEquals("Evidence is missing", postponementDAO.getPostponement(id).getRejectionReason());
	}

	@Test
	public void studentRefreshesTheStatusOfAnApplicationInPlace() {
		int id = cloudApplicationFor("R0004444", "COMP8040", 24248);
		login("R0004444");
		driver.get(baseUrl + "/student/applications");
		By status = By.cssSelector("tr[data-module-id='" + id + "'] [data-status-cell]");
		assertTrue(waitFor(status).getText().contains("Pending"));

		// The decision is made elsewhere; the student only presses "Refresh status".
		postponementDAO.updatePostponementStatusIfPending(id, "Rejected", "L001", "Form incomplete", false);
		String page = driver.getCurrentUrl();
		waitFor(By.id("refreshApplications")).click();
		new WebDriverWait(driver, Duration.ofSeconds(15))
				.until(ExpectedConditions.textToBePresentInElementLocated(status, "Rejected"));
		assertEquals(page, driver.getCurrentUrl());
		assertTrue(driver.findElement(By.cssSelector("tr[data-module-id='" + id + "'] [data-decision-cell]"))
				.getText().contains("Form incomplete"));
		assertTrue(waitFor(By.id("apiNotice")).getText().contains("Status updated"));
		assertFalse(driver.findElements(By.cssSelector("tr[data-module-id='" + id + "'] [data-dialog='withdrawModule']"))
				.size() > 0);
	}

	@Test
	public void theRestApiRejectsUnauthenticatedAndForbiddenCalls() {
		driver.manage().deleteAllCookies();
		driver.get(baseUrl + "/api/postponements/mine");
		assertFalse("an unauthenticated API call is not redirected to the login page",
				driver.getCurrentUrl().contains("/login"));
		login("R0004444");
		driver.get(baseUrl + "/api/postponements/mine");
		assertTrue(driver.getPageSource().contains("["));
		driver.get(baseUrl + "/api/students");
		assertFalse("a student may not list students", driver.getPageSource().contains("R0004444\""));
	}
}
