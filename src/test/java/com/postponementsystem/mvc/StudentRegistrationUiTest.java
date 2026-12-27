package com.postponementsystem.mvc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.Duration;
import java.util.List;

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

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration("classpath:repository-context.xml")
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class, DbUnitTestExecutionListener.class })
@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
public class StudentRegistrationUiTest {
	@Autowired
	private DataSource dataSource;
	private WebDriver driver;
	private String baseUrl;

	@Before
	public void setUp() {
		driver = HeadlessChromeDriver.create();
		driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(3));
		baseUrl = System.getProperty("postponement.ui.baseUrl", "http://localhost:8080/PostponementSystem")
				.replaceAll("/+$", "");
	}

	@After
	public void tearDown() {
		if (driver != null) {
			driver.quit();
		}
	}

	@Test
	public void listAndViewShowStudentProgrammeAndModulesReadOnly() {
		UiLogin.loginAs(driver, baseUrl, "ADMIN");
		driver.get(baseUrl + "/admin/student/listall");
		List<WebElement> headers = driver.findElements(By.cssSelector("#studentTable thead th"));
		assertEquals(List.of("Student ID", "First name", "Last name", "Programme", "Email", "Actions"),
				headers.stream().map(WebElement::getText).toList());
		WebElement row = driver.findElement(By.cssSelector(
				"#studentTable button[data-dialog='viewStudent'][data-student-id='R0004444']"))
				.findElement(By.xpath("./ancestor::tr"));
		assertEquals("KCMSD_Y5", row.findElements(By.tagName("td")).get(3).getText());
		row.findElement(By.cssSelector("button[data-dialog='viewStudent']")).click();
		WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
		wait.until(ExpectedConditions.textToBePresentInElementLocated(
				By.cssSelector("#viewStudent [data-fragment]"), "24248"));
		String details = driver.findElement(By.id("viewStudent")).getText();
		assertTrue(details.contains("R0004444"));
		assertTrue(details.contains("Bill"));
		assertTrue(details.contains("KCMSD_Y5"));
		assertTrue(details.contains("Cloud Application Frameworks"));
		assertTrue(driver.findElements(By.cssSelector("#viewStudent input, #viewStudent select, #viewStudent textarea")).isEmpty());

		new JdbcTemplate(dataSource).update("delete from registration where Student_ID = ?", "R0004444");
		driver.get(baseUrl + "/admin/student/listall");
		row = driver.findElement(By.cssSelector(
				"#studentTable button[data-dialog='viewStudent'][data-student-id='R0004444']"))
				.findElement(By.xpath("./ancestor::tr"));
		assertEquals("No programme", row.findElements(By.tagName("td")).get(3).getText());
		row.findElement(By.cssSelector("button[data-dialog='viewStudent']")).click();
		wait.until(ExpectedConditions.textToBePresentInElementLocated(
				By.cssSelector("#viewStudent [data-fragment]"), "No modules"));
	}

	@Test
	public void addsStudentWithSelectedProgrammeAndModules() {
		UiLogin.loginAs(driver, baseUrl, "ADMIN");
		driver.get(baseUrl + "/admin/student/listall");
		driver.findElement(By.cssSelector("button[data-dialog='addStudent']")).click();
		driver.findElement(By.id("addStudentId")).sendKeys("R0009999");
		driver.findElement(By.id("addStudentFirst")).sendKeys("New");
		driver.findElement(By.id("addStudentLast")).sendKeys("Student");
		driver.findElement(By.id("addStudentEmail")).sendKeys("new@example.test");
		new Select(driver.findElement(By.id("newStudentProgramme"))).selectByValue("KCLDC_Y4");
		WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
		wait.until(ExpectedConditions.visibilityOfElementLocated(
				By.cssSelector("#addStudent input[name='crns'][value='22780']")));
		assertTrue(driver.findElements(By.cssSelector("#addStudent input[name='crns'][value='24248']")).isEmpty());
		driver.findElement(By.cssSelector("#addStudent input[name='crns'][value='22780']")).click();
		driver.findElement(By.cssSelector("#addStudent input[name='crns'][value='23317']")).click();
		WebElement oldPage = driver.findElement(By.tagName("html"));
		driver.findElement(By.cssSelector("#addStudent button[type='submit']")).click();
		wait.until(ExpectedConditions.stalenessOf(oldPage));
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		assertEquals(Integer.valueOf(2), jdbc.queryForObject(
				"select count(*) from registration where Student_ID = ? and Programme_ID = ?",
				Integer.class, "R0009999", "KCLDC_Y4"));
		WebElement row = driver.findElement(By.cssSelector(
				"#studentTable button[data-dialog='viewStudent'][data-student-id='R0009999']"))
				.findElement(By.xpath("./ancestor::tr"));
		assertEquals("KCLDC_Y4", row.findElements(By.tagName("td")).get(3).getText());
	}

	@Test
	public void addingWithProgrammeButNoModulesPreservesInputAndDoesNotCreateStudent() {
		UiLogin.loginAs(driver, baseUrl, "ADMIN");
		driver.get(baseUrl + "/admin/student/listall");
		driver.findElement(By.cssSelector("button[data-dialog='addStudent']")).click();
		driver.findElement(By.id("addStudentId")).sendKeys("R0009998");
		driver.findElement(By.id("addStudentFirst")).sendKeys("New");
		driver.findElement(By.id("addStudentLast")).sendKeys("Student");
		driver.findElement(By.id("addStudentEmail")).sendKeys("new@example.test");
		new Select(driver.findElement(By.id("newStudentProgramme"))).selectByValue("KCLDC_Y4");
		WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
		wait.until(ExpectedConditions.visibilityOfElementLocated(
				By.cssSelector("#addStudent input[name='crns'][value='22780']")));
		WebElement oldPage = driver.findElement(By.tagName("html"));
		driver.findElement(By.cssSelector("#addStudent button[type='submit']")).click();
		wait.until(ExpectedConditions.stalenessOf(oldPage));
		assertTrue(driver.findElement(By.cssSelector(".flash-message")).getText().contains("at least one module"));
		assertEquals("R0009998", driver.findElement(By.id("studentId")).getAttribute("value"));
		assertEquals("KCLDC_Y4", new Select(driver.findElement(By.id("newStudentProgramme")))
				.getFirstSelectedOption().getAttribute("value"));
		assertEquals(Integer.valueOf(0), new JdbcTemplate(dataSource).queryForObject(
				"select count(*) from student where Student_ID = ?", Integer.class, "R0009998"));
	}

	@Test
	public void invalidModuleDoesNotCreateStudentAndPreservesSelectedModule() {
		UiLogin.loginAs(driver, baseUrl, "ADMIN");
		driver.get(baseUrl + "/admin/student/addNew");
		driver.findElement(By.id("studentId")).sendKeys("R0009998");
		driver.findElement(By.id("firstName")).sendKeys("New");
		driver.findElement(By.id("lastName")).sendKeys("Student");
		driver.findElement(By.id("email")).sendKeys("new@example.test");
		new Select(driver.findElement(By.id("newStudentProgramme"))).selectByValue("KCLDC_Y4");
		WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
		wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("input[name='crns'][value='22780']")));
		driver.findElement(By.cssSelector("input[name='crns'][value='22780']")).click();
		((JavascriptExecutor) driver).executeScript("var field = document.createElement('input');"
				+ " field.type = 'hidden'; field.name = 'crns'; field.value = '24248';"
				+ " document.querySelector('form[action=addNew]').appendChild(field);");
		WebElement oldPage = driver.findElement(By.tagName("html"));
		driver.findElement(By.cssSelector("input[type='submit'][value='Save']")).click();
		wait.until(ExpectedConditions.stalenessOf(oldPage));
		assertTrue(driver.findElement(By.cssSelector(".flash-message")).getText().contains("selected programme"));
		assertTrue(driver.findElement(By.cssSelector("input[name='crns'][value='22780']")).isSelected());
		assertEquals("R0009998", driver.findElement(By.id("studentId")).getAttribute("value"));
		assertEquals(Integer.valueOf(0), new JdbcTemplate(dataSource).queryForObject(
				"select count(*) from student where Student_ID = ?", Integer.class, "R0009998"));
	}

	@Test
	public void editButtonIncludesProgrammeAndModuleControls() {
		UiLogin.loginAs(driver, baseUrl, "ADMIN");
		driver.get(baseUrl + "/admin/student/listall");
		By edit = By.cssSelector("#studentTable button[data-dialog='editStudent'][data-student-id='R0004444']");
		driver.findElement(edit).click();
		WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
		wait.until(ExpectedConditions.visibilityOfElementLocated(
				By.cssSelector("#editStudent input[name='crns'][value='24248']")));
		assertTrue(driver.findElement(By.cssSelector("#editStudent input[name='crns'][value='24248']")).isSelected());
		assertEquals("Bill", driver.findElement(By.id("editStudentFirst")).getAttribute("value"));
		driver.findElement(By.id("editStudentFirst")).clear();
		driver.findElement(By.id("editStudentFirst")).sendKeys("William");

		new Select(driver.findElement(By.id("registrationProgramme"))).selectByValue("KCLDC_Y4");
		wait.until(ExpectedConditions.visibilityOfElementLocated(
				By.cssSelector("#editStudent input[name='crns'][value='22780']")));
		assertTrue(driver.findElement(By.id("editStudent")).getDomAttribute("open") != null);
		assertEquals("William", driver.findElement(By.id("editStudentFirst")).getAttribute("value"));
		assertTrue(driver.findElements(By.cssSelector("#editStudent input[name='crns'][value='24248']")).isEmpty());
		driver.findElement(By.cssSelector("#editStudent input[name='crns'][value='22780']")).click();
		driver.findElement(By.cssSelector("#editStudent input[name='confirmed']")).click();
		WebElement oldPage = driver.findElement(By.tagName("html"));
		driver.findElement(By.xpath("//button[normalize-space()='Save Programme / Modules']")).click();
		wait.until(ExpectedConditions.alertIsPresent()).dismiss();
		assertEquals("William", driver.findElement(By.id("editStudentFirst")).getAttribute("value"));
		driver.findElement(By.xpath("//button[normalize-space()='Save Programme / Modules']")).click();
		wait.until(ExpectedConditions.alertIsPresent()).accept();
		wait.until(ExpectedConditions.stalenessOf(oldPage));
		assertTrue(driver.findElement(By.id("myTable")).getText().contains("KCLDC_Y4"));
		assertTrue(driver.findElement(By.id("moduleTable")).getText().contains("22780"));
		assertTrue("Personal details are saved separately", driver.findElement(By.id("myTable")).getText().contains("Bill"));

		driver.get(baseUrl + "/admin/student/listall");
		driver.findElement(edit).click();
		WebElement firstName = driver.findElement(By.id("editStudentFirst"));
		firstName.clear();
		firstName.sendKeys("William");
		wait.until(ExpectedConditions.visibilityOfElementLocated(
				By.cssSelector("#editStudent input[name='crns'][value='23317']"))).click();
		driver.findElement(By.cssSelector("#editStudent > form button[type='submit']")).click();
		wait.until(ExpectedConditions.alertIsPresent()).dismiss();
		assertEquals("William", firstName.getAttribute("value"));
		oldPage = driver.findElement(By.tagName("html"));
		driver.findElement(By.cssSelector("#editStudent > form button[type='submit']")).click();
		wait.until(ExpectedConditions.alertIsPresent()).accept();
		wait.until(ExpectedConditions.stalenessOf(oldPage));
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		assertEquals("William", jdbc.queryForObject("select Firstname from student where Student_ID = ?",
				String.class, "R0004444"));
		assertEquals(Integer.valueOf(1), jdbc.queryForObject(
				"select count(*) from registration where Student_ID = ? and CRN = ?",
				Integer.class, "R0004444", 22780));
	}

	@Test
	public void administratorChangesStudentProgrammeAndModules() {
		UiLogin.loginAs(driver, baseUrl, "ADMIN");
		driver.get(baseUrl + "/admin/student/listall");
		driver.findElement(By.linkText("R0004444")).click();
		assertTrue(driver.findElement(By.id("myTable")).getText().contains("KCMSD_Y5"));
		assertTrue(driver.findElement(By.id("moduleTable")).getText().contains("Cloud Application Frameworks"));
		assertTrue(driver.findElement(By.id("moduleTable")).getText().contains("24248"));

		driver.findElement(By.linkText("Edit Programme / Modules")).click();
		assertTrue(driver.findElement(By.cssSelector("input[name='crns'][value='24248']")).isSelected());
		assertFalse(driver.findElement(By.cssSelector("input[name='crns'][value='24249']")).isSelected());
		driver.findElement(By.linkText("Cancel")).click();
		assertTrue(driver.findElement(By.id("moduleTable")).getText().contains("24248"));

		driver.findElement(By.linkText("Edit Programme / Modules")).click();
		WebElement oldPage = driver.findElement(By.tagName("html"));
		new Select(driver.findElement(By.id("registrationProgramme"))).selectByValue("KCLDC_Y4");
		new WebDriverWait(driver, Duration.ofSeconds(30)).until(ExpectedConditions.stalenessOf(oldPage));
		assertTrue(driver.findElements(By.cssSelector("input[name='crns'][value='24248']")).isEmpty());
		assertEquals(1, driver.findElements(By.cssSelector("input[name='crns'][value='22780']")).size());
		assertEquals(1, driver.findElements(By.cssSelector("input[name='crns'][value='23317']")).size());

		((JavascriptExecutor) driver).executeScript("var field = document.createElement('input');"
				+ " field.type = 'hidden'; field.name = 'crns'; field.value = 'invalid';"
				+ " document.querySelector('#registrationManagement form[method=post]').appendChild(field);");
		driver.findElement(By.cssSelector("input[name='confirmed']")).click();
		save();
		assertTrue(driver.findElement(By.cssSelector(".flash-message")).getText().contains("Select valid module offerings"));
		driver.findElement(By.cssSelector("input[name='confirmed']")).click();
		save();
		assertTrue(driver.findElement(By.cssSelector(".flash-message")).getText().contains("at least one module"));
		assertEquals("KCLDC_Y4", new Select(driver.findElement(By.id("registrationProgramme")))
				.getFirstSelectedOption().getAttribute("value"));
		driver.findElement(By.cssSelector("input[name='crns'][value='22780']")).click();
		driver.findElement(By.cssSelector("input[name='crns'][value='23317']")).click();
		driver.findElement(By.cssSelector("input[name='confirmed']")).click();
		save();

		assertTrue(driver.findElement(By.cssSelector(".flash-message")).getText().contains("have been updated"));
		assertTrue(driver.findElement(By.id("myTable")).getText().contains("KCLDC_Y4"));
		String savedModules = driver.findElement(By.id("moduleTable")).getText();
		assertTrue(savedModules.contains("22780"));
		assertTrue(savedModules.contains("23317"));
		assertFalse(savedModules.contains("24248"));
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		assertEquals(Integer.valueOf(2), jdbc.queryForObject(
				"select count(*) from registration where Student_ID = ? and Programme_ID = ?",
				Integer.class, "R0004444", "KCLDC_Y4"));
		assertEquals(Integer.valueOf(0), jdbc.queryForObject(
				"select count(*) from registration where Student_ID = ? and Programme_ID = ?",
				Integer.class, "R0004444", "KCMSD_Y5"));
	}

	@Test
	public void administratorAssignsProgrammeToStudentWithoutRegistrations() {
		new JdbcTemplate(dataSource).update("delete from registration where Student_ID = ?", "R0004444");
		UiLogin.loginAs(driver, baseUrl, "ADMIN");
		driver.get(baseUrl + "/admin/student/display/id/R0004444");
		assertTrue(driver.findElement(By.id("myTable")).getText().contains("No programme"));
		driver.findElement(By.linkText("Edit Programme / Modules")).click();
		WebElement oldPage = driver.findElement(By.tagName("html"));
		new Select(driver.findElement(By.id("registrationProgramme"))).selectByValue("KCMSD_Y5");
		new WebDriverWait(driver, Duration.ofSeconds(30)).until(ExpectedConditions.stalenessOf(oldPage));
		assertTrue(driver.findElements(By.cssSelector("input[name='confirmed']")).isEmpty());
		driver.findElement(By.cssSelector("input[name='crns'][value='24249']")).click();
		save();
		assertTrue(driver.findElement(By.id("myTable")).getText().contains("KCMSD_Y5"));
		assertTrue(driver.findElement(By.id("moduleTable")).getText().contains("24249"));
	}

	private void save() {
		WebElement oldPage = driver.findElement(By.tagName("html"));
		driver.findElement(By.xpath("//button[normalize-space()='Save']")).click();
		new WebDriverWait(driver, Duration.ofSeconds(30)).until(ExpectedConditions.stalenessOf(oldPage));
	}
}
