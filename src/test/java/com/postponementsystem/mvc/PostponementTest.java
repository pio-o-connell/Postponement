package com.postponementsystem.mvc;

import java.io.File;
import java.time.Duration;
import java.util.List;
import org.junit.*;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;
import org.openqa.selenium.*;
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
import com.postponementsystem.domain.Postponement;
import com.postponementsystem.repository.PostponementDAO;



// TODO: Auto-generated Javadoc

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class,
		DbUnitTestExecutionListener.class })
public class PostponementTest {
	
	/** The PostponementDAO. */
	@Autowired
	PostponementDAO postponementDAO;
	
	/** The driver. */
	private WebDriver driver;
	
	/** The base url. */
	private String baseUrl;
	
	/** The verification errors. */
	private StringBuffer verificationErrors = new StringBuffer();

	 
  	@Before
	  public void setUp() throws Exception {
	    driver = HeadlessChromeDriver.create();
	    baseUrl = System.getProperty("postponement.ui.baseUrl", "http://localhost:8080/PostponementSystem").replaceAll("/+$", "");
	    driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(3));
	  }
	
	 
  	@Test
	  @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	  public void testCreatePostponement() throws Exception {
		
	    UiLogin.loginAs(driver, baseUrl, "R0004444");
	    int rowsBefore = postponementDAO.countRows();
	    driver.get(baseUrl + "/admin/postponement/addModulePostponementPage1");
	    assertEquals("Add New Module Postponement | Postponement", driver.getTitle());

	    WebElement elem = driver.findElement(By.cssSelector("input[type='file']"));
	    elem.sendKeys(new File("src/main/webapp/resources/form/Withdrawal_Form.pdf").getAbsolutePath());
	    
	    new Select(driver.findElement(By.id("crn"))).selectByVisibleText("Cloud Application Frameworks");
	    driver.findElement(By.id("reason")).sendKeys("Serious illness during the semester");
	    driver.findElement(By.xpath("//button[normalize-space()='Continue']")).click(); 
	    new WebDriverWait(driver, Duration.ofSeconds(20)).until(
	    		ExpectedConditions.elementToBeClickable(By.cssSelector("#reviewSubmission[open] [data-confirm-submit]"))).click();
	      
	    //instructing Selenium to wait for following page to load by searching for element on next page
	    WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(40));
	    WebElement element2 = wait.until(ExpectedConditions.elementToBeClickable(By.id("moduleApplicationsTable")));
	   
	    int rowCount = postponementDAO.countRows();
		assertEquals(rowsBefore + 1, rowCount);

		// Confirm correct Module Codes, the automatic routing and the persisted reason;
		List<Postponement> studentPostponements = postponementDAO.listPostponementsByStudent("R0004444");
		assertEquals("COMP8040", studentPostponements.get(0).getModuleId());
		assertEquals("KCMSD_Y5",studentPostponements.get(0).getProgrammeId());
		assertEquals("L001", studentPostponements.get(0).getLectId());
		assertEquals("Serious illness during the semester", studentPostponements.get(0).getReason());
	  }
	
	

  	@Test
	  @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	  public void testCreatePostponementProg() throws Exception {
	    UiLogin.loginAs(driver, baseUrl, "R0004444");
	    int rowsBefore = postponementDAO.countRows();
	    driver.get(baseUrl + "/admin/postponement/addProgrammePostponementPage1");
	    assertEquals("Add New Programme Postponement | Postponement", driver.getTitle());
	    
	    WebElement elem = driver.findElement(By.cssSelector("input[type='file']"));
	    elem.sendKeys(new File("src/main/webapp/resources/form/Withdrawal_Form.pdf").getAbsolutePath());
	    driver.findElement(By.id("reason")).sendKeys("Moving abroad for a year");
	    
	    driver.findElement(By.xpath("//button[normalize-space()='Continue']")).click();
	    new WebDriverWait(driver, Duration.ofSeconds(20)).until(
	    		ExpectedConditions.elementToBeClickable(By.cssSelector("#reviewSubmission[open] [data-confirm-submit]"))).click();
	    
	    WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(40));
	    WebElement element2 = wait.until(ExpectedConditions.elementToBeClickable(By.id("programmeApplicationsTable")));
	    
	    int rowCount = postponementDAO.countRows();
		assertEquals(rowsBefore + 1, rowCount);
		assertNotNull(postponementDAO.listPostponementsByStudent("R0004444").get(0).getGroupId());
	  }
	  
	
   	@After
	   public void tearDown() throws Exception {
	    if (driver != null) {
	      driver.quit();
	    }
	    String verificationErrorString = verificationErrors.toString();
	    if (!"".equals(verificationErrorString)) {
	      fail(verificationErrorString);
	    }
	    
	  }

	
}

