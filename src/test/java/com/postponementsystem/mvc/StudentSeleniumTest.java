package com.postponementsystem.mvc;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import java.time.Duration;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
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
import com.postponementsystem.domain.Student;
import com.postponementsystem.repository.PostponementDAO;
import com.postponementsystem.repository.StudentDAO;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class,
		DbUnitTestExecutionListener.class })

public class StudentSeleniumTest {

	@Autowired
	StudentDAO studentDAO;
	@Autowired
	PostponementDAO postponementDAO;
	
	private WebDriver driver;
	private String baseUrl;
	private StringBuffer verificationErrors = new StringBuffer();

	
	 @Before
	  public void setUp() throws Exception {
	    driver = HeadlessChromeDriver.create();
	    baseUrl = System.getProperty("postponement.ui.baseUrl", "http://localhost:8080/PostponementSystem").replaceAll("/+$", "");
	    driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(3));
	   
	  }

	 private void loginAndOpenStudentList() {
		 UiLogin.loginAs(driver, baseUrl, "ADMIN");
		 driver.get(baseUrl + "/admin/student/listall");
	 }

	 private void loginAndOpenAddStudent() {
		 UiLogin.loginAs(driver, baseUrl, "ADMIN");
		 driver.get(baseUrl + "/admin/student/addNew");
	 }

	 private void editFirstStudentLastName(String lastName) {
		 driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr[1]//button[normalize-space()='Edit']")).click();
		 driver.findElement(By.cssSelector("#editStudent input[name='lastName']")).clear();
		 driver.findElement(By.cssSelector("#editStudent input[name='lastName']")).sendKeys(lastName);
		 driver.findElement(By.cssSelector("#editStudent button[type='submit']")).click();
		 new WebDriverWait(driver, Duration.ofSeconds(20)).until(ExpectedConditions.urlContains("/admin/student/update"));
	 }

	 private void clickDeleteStudentLink() {
		 driver.findElement(By.linkText("Delete student")).click();
	 }
	 
	 
	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void StudentListAllSeleniumTest() throws InterruptedException{
		 loginAndOpenStudentList();
		 Thread.sleep(1000);
		 assertEquals("Students List | Postponement", driver.getTitle());
		 assertEquals("List of Students", driver.findElement(By.cssSelector(".page-body h4")).getText());
		 Thread.sleep(1000);
		 int numStudentsDB = studentDAO.listStudents().size();
		 int numStudentsOnScreen = driver.findElements(By.xpath("//table[@id='studentTable']/tbody/tr/td[1]/a")).size();
		 assertEquals(numStudentsDB, numStudentsOnScreen);
	 }
	 
	 
	
	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void AddNewStudentSeleniumTest() throws InterruptedException{
		 
		 int numStudentsDBBefore = studentDAO.listStudents().size();
		 
		 loginAndOpenAddStudent();
		 driver.findElement(By.id("studentId")).clear();
		 driver.findElement(By.id("studentId")).sendKeys("R12345");
		 driver.findElement(By.id("firstName")).clear();
		 driver.findElement(By.id("firstName")).sendKeys("John");
		 driver.findElement(By.id("lastName")).clear();
		 driver.findElement(By.id("lastName")).sendKeys("Brown");
		 driver.findElement(By.id("email")).clear();
		 driver.findElement(By.id("email")).sendKeys("johnb@cit.ie");
		 driver.findElement(By.xpath("//input[@value='Save']")).click();
		 Thread.sleep(1000);
		 int numStudentsOnScreenAfter = driver.findElements(By.xpath("//table[@id='studentTable']/tbody/tr/td[1]/a")).size();
		 int numStudentsDBAfter = studentDAO.listStudents().size();
		 assertEquals(numStudentsDBAfter, numStudentsOnScreenAfter);
		 assertEquals(numStudentsDBAfter, numStudentsDBBefore+1);
		 Thread.sleep(1000);
		 assertEquals("John", studentDAO.getStudent("R12345").getFirstName());
		 assertEquals("Brown", studentDAO.getStudent("R12345").getLastName());
		 assertEquals("johnb@cit.ie", studentDAO.getStudent("R12345").getEmail());
		 
		 assertEquals("Students List | Postponement", driver.getTitle());
		 assertEquals("Student R12345 has been added", 
				 driver.findElement(By.xpath("//div[contains(@class, 'message')]/h4")).getText());
		 Thread.sleep(1000);
		 assertEquals("R12345", driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr["+numStudentsOnScreenAfter+"]/td[1]/a")).getText());
		 assertEquals("John", driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr["+numStudentsOnScreenAfter+"]/td[2]/h3")).getText());
		 assertEquals("Brown", driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr["+numStudentsOnScreenAfter+"]/td[3]/h3")).getText());
		 assertEquals("johnb@cit.ie", driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr["+numStudentsOnScreenAfter+"]/td[4]/h3")).getText());
		 	 
		 }
	 
	
	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void AddStudentDuplicateIdSeleniumTest() throws InterruptedException{
		 
		 int numStudentsDBBefore = studentDAO.listStudents().size();
		 
		 loginAndOpenAddStudent();
		 Thread.sleep(1000);
		 driver.findElement(By.id("studentId")).clear();
		 driver.findElement(By.id("studentId")).sendKeys("R0004444"); //same as an existing student
		 driver.findElement(By.id("firstName")).clear();
		 driver.findElement(By.id("firstName")).sendKeys("John");
		 driver.findElement(By.id("lastName")).clear();
		 driver.findElement(By.id("lastName")).sendKeys("Brown");
		 driver.findElement(By.id("email")).clear();
		 driver.findElement(By.id("email")).sendKeys("johnb@cit.ie");
		 driver.findElement(By.xpath("//input[@value='Save']")).click();
		 
		 int numStudentsOnScreenAfter = driver.findElements(By.xpath("//table[@id='studentTable']/tbody/tr/td[1]/a")).size();
		 int numStudentsDBAfter = studentDAO.listStudents().size();
		 assertEquals(numStudentsDBAfter, numStudentsOnScreenAfter); //testing that number on screen matches number in DB
		 assertEquals(numStudentsDBAfter, numStudentsDBBefore); //testing that no change in the DB
		 
		 Thread.sleep(1000);
		 assertEquals("Students List | Postponement", driver.getTitle());
		 assertEquals("Creation of new student failed.", 
				 driver.findElement(By.xpath("//div[contains(@class, 'message')]/h4")).getText());
	 }
	 

	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void AddStudentInvalidSeleniumTest() throws InterruptedException{
		 
		 int numStudentsDBBefore = studentDAO.listStudents().size();
		 
		 loginAndOpenAddStudent();
		 driver.findElement(By.id("studentId")).clear();
		 driver.findElement(By.id("studentId")).sendKeys("R12345");
		 driver.findElement(By.id("firstName")).clear();
		 driver.findElement(By.id("firstName")).sendKeys("J");
		 driver.findElement(By.id("lastName")).clear();
		 driver.findElement(By.id("lastName")).sendKeys("B");
		 driver.findElement(By.id("email")).clear();
		 driver.findElement(By.id("email")).sendKeys("johnb@cit.ie");
		 driver.findElement(By.xpath("//input[@value='Save']")).click();
		 
		 int numStudentsDBAfter = studentDAO.listStudents().size();
		 assertEquals(numStudentsDBAfter, numStudentsDBBefore); //testing that no change in the DB
		 Thread.sleep(1000);
		 assertEquals("Add New Student | Postponement", driver.getTitle());
		 assertEquals("First name must be not less than two and not more than 30 characters", driver.findElement(By.id("firstName.errors")).getText());
		 assertEquals("Last name must be not less than two and not more than 30 characters", driver.findElement(By.id("lastName.errors")).getText());

	 }
	 
	
	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void AddStudentInvalidEmailSeleniumTest() throws InterruptedException{
		 
		 int numStudentsDBBefore = studentDAO.listStudents().size();
		 
		 loginAndOpenAddStudent();
		 driver.findElement(By.id("studentId")).clear();
		 driver.findElement(By.id("studentId")).sendKeys("R12345");
		 driver.findElement(By.id("firstName")).clear();
		 driver.findElement(By.id("firstName")).sendKeys("John");
		 driver.findElement(By.id("lastName")).clear();
		 driver.findElement(By.id("lastName")).sendKeys("Brown");
		 driver.findElement(By.id("email")).clear();
		 driver.findElement(By.id("email")).sendKeys("johnb");
		 driver.findElement(By.xpath("//input[@value='Save']")).click();
		 
		 int numStudentsDBAfter = studentDAO.listStudents().size();
		 assertEquals(numStudentsDBAfter, numStudentsDBBefore); //testing that no change in the DB
		 Thread.sleep(1000);
		 assertEquals("Add New Student | Postponement", driver.getTitle());
		 
	 }
	 
	
	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void SearchStudentByIdSeleniumTest() throws InterruptedException{
		 postponementDAO.createModulePostponement("R0020934", "COMP8038", 23317);//creating some postponements in the database
		 postponementDAO.createModulePostponement("R0020934", "COMP8016", 22780);
		 UiLogin.loginAs(driver, baseUrl, "ADMIN");
		 driver.get(baseUrl + "/admin/student/advancedlist");
		 Thread.sleep(1000);
		 new Select(driver.findElement(By.id("studentId"))).selectByVisibleText("R0020934");
		 Thread.sleep(1000);
		 driver.findElement(By.xpath("//input[@value='Search']")).click();
		 Thread.sleep(1000);
		 assertEquals("Display Student | Postponement", driver.getTitle());
		 assertEquals("Student R0020934", driver.findElement(By.cssSelector(".page-body h4")).getText());
		 assertEquals("R0020934", driver.findElement(By.xpath("//table[@id='myTable']/tbody/tr/td/h3")).getText());
		 Thread.sleep(1000);
		 assertEquals("Jean", driver.findElement(By.xpath("//table[@id='myTable']/tbody/tr/td[2]/h3")).getText());
		 assertEquals("Maguire", driver.findElement(By.xpath("//table[@id='myTable']/tbody/tr/td[3]/h3")).getText());
		 assertEquals("KCLDC_Y4", driver.findElement(By.xpath("//table[@id='myTable']/tbody/tr/td[4]/a")).getText());
		 Thread.sleep(1000);
		 assertEquals("jeanmaguire6@myCIT.ie", driver.findElement(By.xpath("//table[@id='myTable']/tbody/tr/td[5]/h3")).getText());
		 assertEquals("Modules:", driver.findElement(By.xpath("//p[normalize-space()='Modules:']")).getText());
		 assertEquals("COMP8016", driver.findElement(By.xpath("//table[@id='moduleTable']/tbody/tr/td/a")).getText());
		 assertEquals("COMP8038", driver.findElement(By.xpath("//table[@id='moduleTable']/tbody/tr[2]/td/a")).getText());
		 assertEquals("Postponements:", driver.findElement(By.xpath("//p[normalize-space()='Postponements:']")).getText());
		 Thread.sleep(1000);
		 assertEquals("COMP8038", driver.findElement(By.xpath("//table[@id='postponementTable']/tbody/tr/td[2]/a")).getText());
		 assertEquals("COMP8016", driver.findElement(By.xpath("//table[@id='postponementTable']/tbody/tr[2]/td[2]/a")).getText());
		 assertEquals("View this student's postponements", driver.findElement(By.linkText("View this student's postponements")).getText());
		 assertEquals("Delete student", driver.findElement(By.linkText("Delete student")).getText());



	 }
	 
	
	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void DeleteStudentSeleniumTest() throws InterruptedException{
		 
		 int numStudentsDBBefore = studentDAO.listStudents().size();
		 String idDelete = "R0004444";
	 
		 loginAndOpenStudentList();
		 Thread.sleep(1000);
		 driver.findElement(By.xpath("//a[contains(text(),'"+ idDelete+"')]")).click();
		 Thread.sleep(1000);
		 assertEquals("Display Student | Postponement", driver.getTitle());
		 assertEquals("Student "+ idDelete, driver.findElement(By.cssSelector(".page-body h4")).getText());
		 Thread.sleep(1000);
		 clickDeleteStudentLink();
		 driver.findElement(By.xpath("//div[@id='popupDialog']//button[normalize-space()='Delete']")).click();
		 Thread.sleep(1000);
		 assertEquals("Students List | Postponement", driver.getTitle());
		 assertEquals("Student "+ idDelete+" has been deleted", driver.findElement(By.cssSelector(".page-body h4")).getText());

		 int numStudentsDBAfter = studentDAO.listStudents().size();
		 assertEquals(numStudentsDBAfter, numStudentsDBBefore-1); //testing that DB has one less student
		 int numStudentsOnScreenAfter = driver.findElements(By.xpath("//table[@id='studentTable']/tbody/tr/td[1]/a")).size();
		 assertEquals(numStudentsDBAfter, numStudentsOnScreenAfter); //testing that screen displays same number of students as DB
		 Thread.sleep(1000);
		 List <Student> studentList = studentDAO.listStudents();
		 List<String> idList = new ArrayList<String>();
		 for(Student student: studentList){
			 idList.add(student.getStudentId());
		 }
		 assertFalse(idList.contains(idDelete)); //testing that no student exists with id just deleted
	 }
	 

	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void DeleteStudentCancelSeleniumTest() throws InterruptedException{
		 
		 int numStudentsDBBefore = studentDAO.listStudents().size();
		 String idDelete = "R0004444";
	 
		 loginAndOpenStudentList();
		 Thread.sleep(1000);
		 driver.findElement(By.xpath("//a[contains(text(),'"+ idDelete+"')]")).click();
		 Thread.sleep(1000);
		 assertEquals("Display Student | Postponement", driver.getTitle());
		 assertEquals("Student "+ idDelete, driver.findElement(By.cssSelector(".page-body h4")).getText());
		 Thread.sleep(1000);
		 clickDeleteStudentLink();
		 driver.findElement(By.xpath("//div[@id='popupDialog']//a[normalize-space()='Cancel']")).click();
		 Thread.sleep(1000);
		 assertEquals("Display Student | Postponement", driver.getTitle());
		 assertEquals("Student "+ idDelete, driver.findElement(By.cssSelector(".page-body h4")).getText());
		 Thread.sleep(1000);
		 int numStudentsDBAfter = studentDAO.listStudents().size();
		 assertEquals(numStudentsDBAfter, numStudentsDBBefore); //testing that DB has the same number of students
		
		 Thread.sleep(1000);
		 List <Student> studentList = studentDAO.listStudents();
		 List<String> idList = new ArrayList<String>();
		 for(Student student: studentList){
			 idList.add(student.getStudentId());
		 }
		 assertTrue(idList.contains(idDelete)); //testing that the student still exists 
		
	 }
	 
	
	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void ModifyStudentSeleniumTest() throws InterruptedException{
		 
		 String idModify = "R0004444";
		 
		 loginAndOpenStudentList();
		 Thread.sleep(1000);
		 
		 //checking that details on screen are as in DB
		 assertEquals(idModify, driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr/td/a")).getText());
		 assertEquals(studentDAO.getStudent(idModify).getFirstName(),
				 driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr/td[2]/h3")).getText());
		 assertEquals(studentDAO.getStudent(idModify).getLastName(), 
				 driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr/td[3]/h3")).getText());
		 assertEquals(studentDAO.getStudent(idModify).getEmail(),
				 driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr/td[4]/h3")).getText());
		 Thread.sleep(1000);
		 editFirstStudentLastName("Walsh");
		 Thread.sleep(1000);
		 assertEquals("Students List | Postponement", driver.getTitle());
		 assertEquals("Student "+idModify+" has been modified", driver.findElement(By.cssSelector(".page-body h4")).getText());
		 assertEquals(idModify, driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr/td/a")).getText());
		 Thread.sleep(1000);
		 
		 //checking that new last name appears on screen 
		 assertEquals("Walsh", driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr/td[3]/h3")).getText());
		 assertEquals("Walsh", studentDAO.getStudent(idModify).getLastName()); //checking that last name has been modified in DB
	 }
	 
	
	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void ModifyLongNameStudentSeleniumTest() throws InterruptedException{
		 
		 String idModify = "R0004444";
		 String originalLastname = studentDAO.getStudent(idModify).getLastName();
		 
		 loginAndOpenStudentList();
		 Thread.sleep(1000);
		 
		 //checking that details on screen are as in DB
		 assertEquals(idModify, driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr/td/a")).getText());
		 assertEquals(studentDAO.getStudent(idModify).getFirstName(),
				 driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr/td[2]/h3")).getText());
		 assertEquals(studentDAO.getStudent(idModify).getLastName(), 
				 driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr/td[3]/h3")).getText());
		 assertEquals(studentDAO.getStudent(idModify).getEmail(),
				 driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr/td[4]/h3")).getText());
		 Thread.sleep(1000);
		 //the Edit popup limits the last name to 30 characters, so an over-long entry is truncated in the browser
		 driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr[1]//button[normalize-space()='Edit']")).click();
		 driver.findElement(By.cssSelector("#editStudent input[name='lastName']")).clear();
		 driver.findElement(By.cssSelector("#editStudent input[name='lastName']"))
				 .sendKeys("O'donoghuefdghjfghjfghjfdghjdgfdjgfdjfghjfghfdghjfdjjh");
		 assertEquals(30, driver.findElement(By.cssSelector("#editStudent input[name='lastName']"))
				 .getAttribute("value").length());
		 driver.findElement(By.cssSelector("#editStudent button[type='submit']")).click();
		 new WebDriverWait(driver, Duration.ofSeconds(20)).until(ExpectedConditions.urlContains("/admin/student/update"));
		 assertEquals("Students List | Postponement", driver.getTitle());
		 assertEquals(idModify, driver.findElement(By.xpath("//table[@id='studentTable']/tbody/tr/td/a")).getText());
		 assertTrue(studentDAO.getStudent(idModify).getLastName().length() <= 30);
		 assertFalse(originalLastname.equals(studentDAO.getStudent(idModify).getLastName()));
	 }
	 
	 
	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void ViewStudentProgrammeModulesSeleniumTest() throws InterruptedException{
		 
		 loginAndOpenStudentList();
		 Thread.sleep(1000);
		 driver.findElement(By.xpath("(//a[contains(text(),'R0004444')])")).click();
		 Thread.sleep(1000);
		 assertEquals("Display Student | Postponement", driver.getTitle());
		 assertEquals("R0004444", driver.findElement(By.xpath("//table[@id='myTable']/tbody/tr/td/h3")).getText());
		 assertEquals("KCMSD_Y5", driver.findElement(By.xpath("//table[@id='myTable']/tbody/tr/td[4]/a")).getText());
		 assertEquals("COMP8040", driver.findElement(By.xpath("//table[@id='moduleTable']/tbody/tr/td/a")).getText());

		 
		 
	 }
	 
	
	 @Test
	 @DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	 public void ViewStudentPostponementsSeleniumTest() throws InterruptedException{
		 postponementDAO.createModulePostponement("R0020934", "COMP8038", 23317);//creating some postponements in the database
		 postponementDAO.createModulePostponement("R0020934", "COMP8016", 22780);		 
		 loginAndOpenStudentList();
		 Thread.sleep(1000);
		 driver.findElement(By.xpath("//a[contains(text(),'R0020934')]")).click();
		 Thread.sleep(1000);
		 driver.findElement(By.linkText("View this student's postponements")).click();
		 Thread.sleep(1000);
		 assertEquals("Postponements List | Postponement", driver.getTitle());
		 assertEquals("R0020934", driver.findElement(By.xpath("//table[@id='myTable']/tbody/tr/td[2]/a")).getText());
		 int numPostponementsOnScreen =  driver.findElements(By.xpath("//table[@id='myTable']/tbody/tr/td[2]/a")).size();
		 int numPostponementsDB = postponementDAO.listPostponementsByStudent("R0020934").size();
		 //checking that the number of postponements on screen matches the DB
		 assertEquals(numPostponementsDB, numPostponementsOnScreen);
		 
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
