package com.postponementsystem.mvc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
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

import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;
import com.postponementsystem.domain.Payment;
import com.postponementsystem.domain.Postponement;
import com.postponementsystem.repository.PaymentDAO;
import com.postponementsystem.repository.PostponementDAO;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class, DbUnitTestExecutionListener.class })
@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
public class SubmissionPaymentUiTest {
	@Autowired
	private PostponementDAO postponementDAO;
	@Autowired
	private PaymentDAO paymentDAO;
	@Autowired
	private DataSource dataSource;

	private WebDriver driver;

	@Before
	public void setUp() {
		driver = HeadlessChromeDriver.create();
		driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(15));
	}

	@After
	public void tearDown() {
		if (driver != null) {
			driver.quit();
		}
	}

	@Test
	public void moduleSubmissionReachesApplicationsWithOnePendingPayment() {
		String baseUrl = System.getProperty("postponement.ui.baseUrl", "http://localhost:8080/PostponementSystem")
				.replaceAll("/+$", "");
		UiLogin.loginAs(driver, baseUrl, "R0004444");
		driver.get(baseUrl + "/student/applications");
		assertTrue("An empty application list must not show payment or refresh notices",
				driver.findElements(By.id("paymentRequiredNotice")).isEmpty()
						&& driver.findElements(By.id("refreshApplications")).isEmpty());
		driver.get(baseUrl + "/admin/postponement/addProgrammePostponementPage1");
		String programmePage = driver.findElement(By.tagName("body")).getText();
		assertTrue(programmePage.contains("Cloud Application Frameworks"));
		assertTrue("Programme summary must not list an unregistered module",
				!programmePage.contains("Business Intelligence"));
		driver.get(baseUrl + "/admin/postponement/addModulePostponementPage1");
		List<WebElement> choices = new Select(driver.findElement(By.id("crn"))).getOptions();
		assertEquals("Only the placeholder and registered module should be selectable", 2, choices.size());
		assertEquals("Cloud Application Frameworks", choices.get(1).getText());
		driver.findElement(By.id("file")).sendKeys(
				new File("src/main/webapp/resources/form/Withdrawal_Form.pdf").getAbsolutePath());
		new Select(driver.findElement(By.id("crn"))).selectByVisibleText("Cloud Application Frameworks");
		driver.findElement(By.id("reason")).sendKeys("Medical appointment");
		driver.findElement(By.xpath("//button[normalize-space()='Continue']")).click();
		assertTrue(driver.findElement(By.cssSelector("#reviewSubmission[open] [data-confirm-submit='PAY_NOW']"))
				.getText().contains("50"));
		new WebDriverWait(driver, Duration.ofSeconds(10))
				.until(ExpectedConditions.elementToBeClickable(
						By.cssSelector("#reviewSubmission[open] [data-confirm-submit='PAY_LATER']"))).click();

		new WebDriverWait(driver, Duration.ofSeconds(15))
				.until(ExpectedConditions.urlContains("/student/applications"));
		assertDismissibleOnce("Postponement saved, but the admissions notification could not be sent.");
		List<Postponement> applications = postponementDAO.listPostponementsByStudent("R0004444").stream()
				.filter(application -> "COMP8040".equals(application.getModuleId()))
				.collect(Collectors.toList());
		assertEquals("One module application must be saved", 1, applications.size());
		Postponement application = applications.get(0);
		Payment payment = paymentDAO.findByApplication("MODULE", application.getPosId());
		assertNotNull("The application must have a payment obligation", payment);
		assertEquals("PENDING", payment.getPaymentStatus());
		assertTrue(driver.findElement(By.id("paymentRequiredNotice")).isDisplayed());
		assertTrue(driver.findElement(By.id("refreshApplications")).isDisplayed());
		WebElement row = driver.findElement(By.cssSelector(
				"#moduleApplicationsTable tr[data-module-id='" + application.getPosId() + "']"));
		assertTrue(row.getText().contains("PENDING"));
		assertTrue(row.getText().contains("Pay Now"));

		paymentDAO.markPaymentSucceeded(payment, "pi_ui_" + payment.getPaymentId());
		driver.navigate().refresh();
		assertTrue("A paid application must not show the payment-required notice",
				driver.findElements(By.id("paymentRequiredNotice")).isEmpty());
		assertTrue(driver.findElement(By.id("refreshApplications")).isDisplayed());
	}

	@Test
	public void programmeCanBeSavedUnpaidFromReview() throws Exception {
		try (java.sql.Connection connection = dataSource.getConnection()) {
			assertTrue("Browser test cleanup requires the isolated in-memory database",
					connection.getMetaData().getURL().startsWith("jdbc:hsqldb:mem:postponement-ui-tests"));
		}
		String baseUrl = System.getProperty("postponement.ui.baseUrl", "http://localhost:8080/PostponementSystem")
				.replaceAll("/+$", "");
		UiLogin.loginAs(driver, baseUrl, "R0004444");
		driver.get(baseUrl + "/admin/postponement/addProgrammePostponementPage1");
		driver.findElement(By.id("reason")).sendKeys("Medical appointment");
		driver.findElement(By.id("file")).sendKeys(
				new File("src/main/webapp/resources/form/Withdrawal_Form.pdf").getAbsolutePath());
		driver.findElement(By.xpath("//button[normalize-space()='Continue']")).click();
		assertTrue(driver.findElement(By.cssSelector("#reviewSubmission[open] [data-confirm-submit='PAY_NOW']"))
				.getText().contains("100"));
		driver.findElement(By.cssSelector("#reviewSubmission[open] [data-confirm-submit='PAY_LATER']")).click();
		new WebDriverWait(driver, Duration.ofSeconds(15)).until(ExpectedConditions.urlContains("/student/applications"));
		Postponement application = postponementDAO.listPostponementsByStudent("R0004444").stream()
				.filter(row -> row.getGroupId() != null).findFirst().orElseThrow();
		try {
			Payment payment = paymentDAO.findByApplication("PROGRAMME", application.getGroupId());
			assertNotNull(payment);
			assertEquals("PENDING", payment.getPaymentStatus());
			assertTrue(driver.findElement(By.tagName("body")).getText().contains("Pay Now"));
		} finally {
			JdbcTemplate jdbc = new JdbcTemplate(dataSource);
			jdbc.update("delete from postponement_history where Pos_ID in (select Pos_ID from postponements where Group_ID = ?)",
					application.getGroupId());
			jdbc.update("delete from payments where Application_Type = 'PROGRAMME' and Application_ID = ?", application.getGroupId());
			jdbc.update("delete from postponements where Group_ID = ?", application.getGroupId());
			jdbc.update("delete from programme_application where Group_ID = ?", application.getGroupId());
		}
	}

	@Test
	public void unregisteredModuleErrorIsShownOnceAndCanBeDismissed() {
		String baseUrl = System.getProperty("postponement.ui.baseUrl", "http://localhost:8080/PostponementSystem")
				.replaceAll("/+$", "");
		UiLogin.loginAs(driver, baseUrl, "R0004444");
		driver.get(baseUrl + "/admin/postponement/addModulePostponementPage1");
		((JavascriptExecutor) driver).executeScript(
				"document.getElementById('crn').add(new Option('Unregistered module', '24249'))");
		new Select(driver.findElement(By.id("crn"))).selectByValue("24249");
		driver.findElement(By.id("reason")).sendKeys("Medical appointment");
		driver.findElement(By.id("file")).sendKeys(
				new File("src/main/webapp/resources/form/Withdrawal_Form.pdf").getAbsolutePath());
		driver.findElement(By.xpath("//button[normalize-space()='Continue']")).click();
		new WebDriverWait(driver, Duration.ofSeconds(10))
				.until(ExpectedConditions.elementToBeClickable(
						By.cssSelector("#reviewSubmission[open] [data-confirm-submit='PAY_LATER']"))).click();

		assertDismissibleOnce("Creation of postponement failed. The selected module is not registered to this student.");
	}

	@Test
	public void missingProgrammeNoticeIsShownOnceAndCanBeDismissed() {
		new JdbcTemplate(dataSource).update("delete from registration where Student_ID = ?", "R0004444");
		String baseUrl = System.getProperty("postponement.ui.baseUrl", "http://localhost:8080/PostponementSystem")
				.replaceAll("/+$", "");
		UiLogin.loginAs(driver, baseUrl, "R0004444");
		driver.get(baseUrl + "/admin/postponement/addProgrammePostponementPage1");

		assertDismissibleOnce("No programme registration was found for your account.");
		assertTrue(driver.findElements(By.cssSelector(".page-body .notice-warning")).isEmpty());

		driver.get(baseUrl + "/student/profile");
		WebElement email = driver.findElement(By.id("profileEmail"));
		email.clear();
		email.sendKeys("student@example.test");
		driver.findElement(By.xpath("//button[normalize-space()='Update email']")).click();
		assertDismissibleOnce("Your email address has been updated.");
		assertTrue(driver.findElement(By.tagName("body")).getText().contains("You are not registered for any modules."));
	}

	private void assertDismissibleOnce(String expected) {
		WebElement flash = new WebDriverWait(driver, Duration.ofSeconds(10))
				.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(".flash-notice")));
		assertTrue(flash.getText().contains(expected));
		String body = driver.findElement(By.tagName("body")).getText();
		assertEquals("The notice must be displayed once", body.indexOf(expected), body.lastIndexOf(expected));
		flash.findElement(By.cssSelector("[data-dismiss-notice]")).click();
		assertTrue(driver.findElements(By.cssSelector(".flash-notice")).isEmpty());
		assertTrue(!driver.findElement(By.tagName("body")).getText().contains(expected));
	}
}
