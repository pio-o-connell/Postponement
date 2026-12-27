package com.postponementsystem.mvc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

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
		driver.get(baseUrl + "/admin/postponement/addModulePostponementPage1");
		driver.findElement(By.id("file")).sendKeys(
				new File("src/main/webapp/resources/form/Withdrawal_Form.pdf").getAbsolutePath());
		new Select(driver.findElement(By.id("crn"))).selectByVisibleText("Cloud Application Frameworks");
		driver.findElement(By.id("reason")).sendKeys("Medical appointment");
		driver.findElement(By.xpath("//button[normalize-space()='Continue']")).click();
		new WebDriverWait(driver, Duration.ofSeconds(10))
				.until(ExpectedConditions.elementToBeClickable(
						By.cssSelector("#reviewSubmission[open] [data-confirm-submit]"))).click();

		new WebDriverWait(driver, Duration.ofSeconds(15))
				.until(ExpectedConditions.urlContains("/student/applications"));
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
}
