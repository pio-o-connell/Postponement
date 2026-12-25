package com.postponementsystem.mvc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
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

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class, DbUnitTestExecutionListener.class })
@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
public class NotificationUiTest {

	@Autowired
	private PostponementDAO postponements;

	private final List<WebDriver> drivers = new ArrayList<>();
	private final String baseUrl = System.getProperty(
			"postponement.ui.baseUrl", "http://localhost:8080/PostponementSystem").replaceAll("/+$", "");

	@After
	public void closeBrowsers() {
		RuntimeException failure = null;
		for (WebDriver driver : drivers) {
			try {
				driver.quit();
			} catch (RuntimeException exception) {
				if (failure == null) {
					failure = exception;
				} else {
					failure.addSuppressed(exception);
				}
			}
		}
		if (failure != null) {
			throw failure;
		}
	}

	@Test
	public void committedDecisionReachesBothStudentSessionsButNotAnotherStudent() {
		int id = postponements.createModulePostponementGetId("R0004444", "COMP8040", 24248, "Test", null);
		WebDriver first = subscribedStudent("R0004444");
		WebDriver second = subscribedStudent("R0004444");
		WebDriver other = subscribedStudent("R0020934");
		WebDriver lecturer = browser("L001");
		lecturer.get(baseUrl + "/home");
		Object response = ((JavascriptExecutor) lecturer).executeAsyncScript(
				"const done = arguments[arguments.length - 1];"
				+ "const token = document.querySelector('meta[name=\"_csrf\"]').content;"
				+ "const header = document.querySelector('meta[name=\"_csrf_header\"]').content;"
				+ "fetch(arguments[0] + '/api/postponements/' + arguments[1] + '/decision', {"
				+ "method:'PUT', credentials:'same-origin',"
				+ "headers:{'Content-Type':'application/json',[header]:token},"
				+ "body:JSON.stringify({decision:'APPROVED'})})"
				+ ".then(response => done(response.status)).catch(error => done(error.toString()));",
				baseUrl, id);
		assertTrue("lecturer decision API failed: " + response, response instanceof Number);
		assertEquals("lecturer decision API response", 200L, ((Number) response).longValue());

		for (WebDriver student : List.of(first, second)) {
			new WebDriverWait(student, Duration.ofSeconds(30)).until(driver ->
					Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript(
							"return window.testNotifications.some(e => e.applicationId === arguments[0]);", id)));
			assertTrue(new WebDriverWait(student, Duration.ofSeconds(10))
					.until(ExpectedConditions.visibilityOfElementLocated(By.id("notificationNotice")))
					.getText().contains("approved"));
		}
		assertEquals("True", postponements.getPostponement(id).getApproval());
		assertEquals(0L, ((Number) ((JavascriptExecutor) other)
				.executeScript("return window.testNotifications.length;")).longValue());
	}

	private WebDriver subscribedStudent(String username) {
		WebDriver driver = browser(username);
		driver.get(baseUrl + "/home");
		((JavascriptExecutor) driver).executeScript(
				"window.testNotifications = []; window.testConnected = false;"
				+ "window.testSource = new EventSource(arguments[0] + '/notifications/stream');"
				+ "window.testSource.addEventListener('connected', () => window.testConnected = true);"
				+ "window.testSource.addEventListener('application-status-changed',"
				+ " e => window.testNotifications.push(JSON.parse(e.data)));", baseUrl);
		new WebDriverWait(driver, Duration.ofSeconds(30)).until(current ->
				Boolean.TRUE.equals(((JavascriptExecutor) current).executeScript("return window.testConnected;")));
		return driver;
	}

	private WebDriver browser(String username) {
		WebDriver driver = HeadlessChromeDriver.create();
		drivers.add(driver);
		driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(3));
		UiLogin.loginAs(driver, baseUrl, username);
		return driver;
	}
}
