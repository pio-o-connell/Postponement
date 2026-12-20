package com.postponementsystem.mvc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.openqa.selenium.By;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Verifies the rendered green indicator under the active menu item for every role. */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class,
		DbUnitTestExecutionListener.class })
@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
public class NavActiveUnderlineUiTest {

	private static final String BASE = System.getProperty("postponement.ui.baseUrl",
			"http://localhost:8080/PostponementSystem").replaceAll("/+$", "");
	private static WebDriver driver;

	@org.junit.Before
	public void startBrowser() {
		driver = HeadlessChromeDriver.create();
	}

	@org.junit.After
	public void stopBrowser() {
		if (driver != null) {
			driver.quit();
		}
	}

	private void assertSingleActive(String expectedText, String shot) throws Exception {
		List<WebElement> active = driver.findElements(By.cssSelector(".site-nav a.active"));
		assertEquals("exactly one active item on " + driver.getCurrentUrl(), 1, active.size());
		WebElement link = active.get(0);
		assertEquals(driver.getCurrentUrl(), expectedText, link.getText().trim());
		assertEquals("page", link.getAttribute("aria-current"));
		JavascriptExecutor js = (JavascriptExecutor) driver;
		String content = (String) js.executeScript("return getComputedStyle(arguments[0], '::after').content;", link);
		String height = (String) js.executeScript("return getComputedStyle(arguments[0], '::after').height;", link);
		String color = (String) js.executeScript("return getComputedStyle(arguments[0], '::after').backgroundColor;", link);
		String decoration = (String) js.executeScript("return getComputedStyle(arguments[0]).textDecorationLine;", link);
		assertTrue("underline pseudo-element drawn", !"none".equals(content));
		assertEquals("2px", height);
		assertEquals("rgb(40, 92, 67)", color);
		assertEquals("none", decoration);
		File out = new File("target/nav-shots/" + shot + ".png");
		out.getParentFile().mkdirs();
		Files.write(out.toPath(), ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES));
	}

	private void clickAndCheck(String linkText, String shot) throws Exception {
		String before = driver.getCurrentUrl();
		WebElement target = driver.findElement(By.xpath("//nav[contains(@class,'site-nav')]//a[normalize-space()='" + linkText + "']"));
		((JavascriptExecutor) driver).executeScript("arguments[0].click();", target);
		if (!"Home".equals(linkText)) {
			try {
				new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(10))
						.until(d -> !d.getCurrentUrl().equals(before));
			} catch (RuntimeException e) {
				Files.write(new File("target/nav-shots/fail-" + shot + ".png").toPath(),
						((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES));
				driver.get(BASE + "/lecturer/pending");
				throw new AssertionError("no navigation from " + before + " title=" + driver.getTitle()
						+ " direct=" + driver.getCurrentUrl() + " | " + driver.getPageSource().replaceAll("\\s+", " ").substring(0, 600), e);
			}
		}
		assertSingleActive(linkText, shot);
	}

	@Test
	public void fontsLoadAndAreUsedByEveryRole() throws Exception {
		String[][] logins = { { null, "/home" }, { "R0004444", null }, { "L001", null }, { "ADMIN", null } };
		for (String[] login : logins) {
			stopBrowser();
			startBrowser();
			if (login[0] != null) {
				UiLogin.loginAs(driver, BASE, login[0]);
			} else {
				driver.get(BASE + login[1]);
			}
			JavascriptExecutor js = (JavascriptExecutor) driver;
			js.executeAsyncScript("var done = arguments[arguments.length - 1];"
					+ "Promise.all([document.fonts.load('700 20px Montserrat'), document.fonts.load('400 16px Roboto')]).then(function(){done(true);});");
			assertTrue("Montserrat loaded", (Boolean) js.executeScript("return document.fonts.check('700 20px Montserrat');"));
			assertTrue("Roboto loaded", (Boolean) js.executeScript("return document.fonts.check('400 16px Roboto');"));
			assertTrue((Boolean) js.executeScript("return Array.from(document.fonts).filter(f => f.status === 'loaded').length >= 2;"));
			String h1 = (String) js.executeScript("return getComputedStyle(document.querySelector('h1')).fontFamily;");
			String nav = (String) js.executeScript("return getComputedStyle(document.querySelector('.site-nav a')).fontFamily;");
			String button = (String) js.executeScript(
					"var b=document.querySelector('.button, button, input[type=submit]'); return b ? getComputedStyle(b).fontFamily : 'Roboto';");
			assertTrue(login[0] + " h1: " + h1, h1.startsWith("Montserrat"));
			assertTrue(login[0] + " nav: " + nav, nav.startsWith("Roboto"));
			assertTrue(login[0] + " button: " + button, button.startsWith("Roboto"));
			driver.manage().deleteAllCookies();
		}
	}

	@Test
	public void anonymousHomeIsUnderlined() throws Exception {
		driver.get(BASE + "/home");
		assertSingleActive("Home", "anonymous-home");
	}

	@Test
	public void studentMenuUnderlinesCurrentPage() throws Exception {
		UiLogin.loginAs(driver, BASE, "R0004444");
		assertSingleActive("Home", "student-home");
		List<String> labels = new ArrayList<>();
		for (WebElement a : driver.findElements(By.cssSelector(".site-nav a"))) {
			labels.add(a.getText().trim());
		}
		for (String label : labels.subList(1, labels.size())) {
			clickAndCheck(label, "student-" + label.replace(' ', '-'));
		}
		driver.navigate().refresh();
		assertSingleActive(labels.get(labels.size() - 1), "student-refresh");
	}

	@Test
	public void lecturerMenuUnderlinesCurrentPage() throws Exception {
		UiLogin.loginAs(driver, BASE, "L001");
		assertSingleActive("Home", "lecturer-home");
		List<String> labels = new ArrayList<>();
		for (WebElement a : driver.findElements(By.cssSelector(".site-nav a"))) {
			labels.add(a.getText().trim());
		}
		for (String label : labels.subList(1, labels.size())) {
			clickAndCheck(label, "lecturer-" + label.replace(' ', '-'));
		}
	}

	@Test
	public void adminMenuUnderlinesCurrentPage() throws Exception {
		try {
			UiLogin.loginAs(driver, BASE, "ADMIN");
		} catch (RuntimeException e) {
			Files.write(new File("target/nav-shots/fail-admin-login.png").toPath(),
					((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES));
			throw e;
		}
		assertSingleActive("Home", "admin-home");
		List<String> labels = new ArrayList<>();
		for (WebElement a : driver.findElements(By.cssSelector(".site-nav a"))) {
			labels.add(a.getText().trim());
		}
		for (String label : labels.subList(1, labels.size())) {
			clickAndCheck(label, "admin-" + label.replace(' ', '-'));
		}
	}
}
