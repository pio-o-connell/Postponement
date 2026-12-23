package com.postponementsystem.repository;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import com.postponementsystem.domain.Student;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.repository.StudentJpaRepository;
import com.postponementsystem.service.StudentServiceImpl;
import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;



@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:test-repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class,
		DbUnitTestExecutionListener.class })

public class StudentJpaRepositoryTest {
	@Autowired
	ApplicationContext autoWireContext;
	StudentJpaRepository studentJpaRepository;
	

	//Test for Create Student method
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testCreateStudent() {
		
		//Confirm table row count
		studentJpaRepository = (StudentJpaRepository) autoWireContext.getBean("studentJpaRepository");
		studentJpaRepository.createStudent("R0008181", "Fiona", "Lynch", "FionaLynch2@myCIT.ie");
		int rowCount = studentJpaRepository.countRows();
		assertEquals(3, rowCount);
	}
	
	//Test for Delete Student method
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testDeleteStudent() {
		
		//Confirm table row count
		studentJpaRepository = (StudentJpaRepository) autoWireContext.getBean("studentJpaRepository");
		studentJpaRepository.deleteStudent("R0004444");
		int rowCount = studentJpaRepository.countRows();
		assertEquals(1, rowCount);
	}
	
	//Test for creating Multiple Students
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testCreateMultipleStudents(){
		
		//Create 3x Students
		Student student1=new Student("R0423744","Tim","Brookes","timbrookes@myCIT.ie");
		Student student2=new Student("R0087945","Barry","Burton","barryburton5@myCIT.ie");
		Student student3=new Student("R0099946","Rebecca","Chambers","rebeccachambers11@myCIT.ie");

		//Add 3x Students to ArrayList
		List<Student> batchLectures=new ArrayList<Student>();
		batchLectures.add(student1);
		batchLectures.add(student2);
		batchLectures.add(student3);
		
		//Confirm table row count
		studentJpaRepository = (StudentJpaRepository) autoWireContext.getBean("studentJpaRepository");
		studentJpaRepository.createMultipleStudents(batchLectures);
		int rowCount = studentJpaRepository.countRows();
		assertEquals(5, rowCount);
	}
	
	//Test for retrieving specfic Student
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testGetStudent(){
		
		//Expected String Values
		String expectedStudentName= "Jean";
		String expectedStudentSurname= "Maguire";
		
		//Actual String Values
		studentJpaRepository = (StudentJpaRepository) autoWireContext.getBean("studentJpaRepository");
		Student actualStudent= studentJpaRepository.getStudent("R0020934");
		String actualStudentName= actualStudent.getFirstName();
		String actualStudentSurname= actualStudent.getLastName();
		
		//Compare Expected vs Actual
		assertEquals(expectedStudentName, actualStudentName);
		assertEquals(expectedStudentSurname, actualStudentSurname);
	}
	
	//Test for retrieving list of Students
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testListStudents(){
		studentJpaRepository = (StudentJpaRepository) autoWireContext.getBean("studentJpaRepository");
		
		//Create ArrayList for expected Emails
		ArrayList<String> expectedEmails=new ArrayList<>();
		String email1="billodonoghue17@myCIT.ie";
    	String email2="jeanmaguire6@myCIT.ie";
    	expectedEmails.add(email1);
        expectedEmails.add(email2);
        
        //Iterate through table and add actual Emails to separate ArrayList
		ArrayList<String> actualEmails = new ArrayList<>();
		List<Student> students=studentJpaRepository.listStudents();
		for (Student record : students){
			actualEmails.add(record.getEmail());
		}
		//Compare both ArrayLists
		assertEquals(expectedEmails,actualEmails);
}
	
	//Test for updating existing Student Email
	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testUpdateEmail(){
		studentJpaRepository = (StudentJpaRepository) autoWireContext.getBean("studentJpaRepository");
		Student sampleStudent= studentJpaRepository.getStudent("R0020934");
		sampleStudent.setEmail("jeanmaguire6@myCIT.ie");
		String result=sampleStudent.toString();
		String expectedResult="Student [StudId=R0020934, FirstName=Jean, LastName=Maguire, Email=jeanmaguire6@myCIT.ie]";
		assertEquals(result,expectedResult);
	}
	
	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void updateStudentTest(){
		studentJpaRepository = (StudentJpaRepository) autoWireContext.getBean("studentJpaRepository");
		studentJpaRepository.updateStudent("R0004444", "Johnny", "Jennings", "jonnyjennings@gmail.com");
		assertEquals("Johnny", studentJpaRepository.getStudent("R0004444").getFirstName());
		assertEquals("Jennings", studentJpaRepository.getStudent("R0004444").getLastName());
		assertEquals("jonnyjennings@gmail.com", studentJpaRepository.getStudent("R0004444").getEmail());
		
	}
	
	@Test
	@DatabaseSetup(value="classpath:databaseEntries.xml", type=DatabaseOperation.CLEAN_INSERT)
	public void deleteMultipleStudentsTest(){
		//set up by adding more students to the database
		studentJpaRepository = (StudentJpaRepository) autoWireContext.getBean("studentJpaRepository");
		List<Student> students = new ArrayList<Student>();
		Student student1 = new Student("R0012333", "Peter", "Pepper", "fdsf");
		Student student2 = new Student("R0012344", "Paul", "Pepper", "fdsf");
		Student student3 = new Student("R0012355", "Paloma", "Pepper", "fdsf");
		students.add(student1);
		students.add(student2);
		students.add(student3);
		
		studentJpaRepository.createMultipleStudents(students);
		
		int numBefore = studentJpaRepository.countRows();
		
		List<Student> studentsToBeDeleted = new ArrayList<Student>();
		studentsToBeDeleted.add(studentJpaRepository.getStudent("R0012333"));
		studentsToBeDeleted.add(studentJpaRepository.getStudent("R0012344"));
		
		studentJpaRepository.deleteMultipleStudents(studentsToBeDeleted);
		
		int numAfter = studentJpaRepository.countRows();
		
		assertEquals(numAfter, numBefore-2);
	
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void testPaginatedStudentsUseStableOrderAndMatchingCounts() {
		studentJpaRepository = (StudentJpaRepository) autoWireContext.getBean("studentJpaRepository");

		List<Student> firstPage = studentJpaRepository.listStudents(false, 0, 1);
		List<Student> lastPage = studentJpaRepository.listStudents(false, 1, 1);

		assertEquals(2, studentJpaRepository.countStudents(false));
		assertEquals("R0004444", firstPage.get(0).getStudentId());
		assertEquals("R0020934", lastPage.get(0).getStudentId());
		assertTrue(studentJpaRepository.listStudents(false, 2, 1).isEmpty());
		assertEquals(2, studentJpaRepository.countStudents(true));

		StudentServiceImpl studentService = new StudentServiceImpl();
		studentService.setStudentDAO(studentJpaRepository);
		PagedResult<Student> invalidPage = studentService.listStudents(false, 100, 1);
		assertEquals(1, invalidPage.getPage());
		assertEquals("R0020934", invalidPage.getContent().get(0).getStudentId());
		assertEquals(1, studentService.listStudents(false, 10, 0).getPageSize());
		PagedResult<Student> cappedPageSize = studentService.listStudents(false, 0, 500);
		assertEquals(100, cappedPageSize.getPageSize());
	}
	
}

