package com.postponementsystem.repository;

import java.util.List;

import javax.sql.DataSource;

import org.springframework.stereotype.Repository;

import com.postponementsystem.domain.Student;

@Repository
public interface StudentDAO {

	/**
	 * This is the method to be used to initialize database resources ie.
	 * connection.
	 */
	public void setDataSource(DataSource ds);

	/**
	 * This is the method to be used to create a record in the Student table.
	 */

	public void createStudent(String studId, String firstName, String lastName,
			String email);

	/**
	 * This is the method to be used to update a student record.
	 */
	public void updateStudent(String id, String firstname, String lastname,
			String email);
	
	/**
	 * This is the method to be used to update a student's email address
	 */
	public void updateStudentEmail(String id, String email);
	
	/**
	 * This is the method to be used to update a student record, last name only
	 */
	public void updateStudent(String id, String lastname);

	/**
	 * This is the method to be used to delete a record from the Student table
	 * corresponding to a passed Student ID.
	 */
	public void deleteStudent(String studId);

	/**
	 * This is the method to be used to create multiple students.
	 */
	public void createMultipleStudents(final List<Student> students);

	/**
	 * This is the method to be used to delete multiple students.
	 */
	public void deleteMultipleStudents(final List<Student> students);

	/**
	 * This is the method to be used to get a Student.
	 */
	public Student getStudent(String id);

	/**
	 * This is the method to be used to list down all the records from the
	 * Student table.
	 */
	public List<Student> listStudents();

	/**
	 * This is the method used to count the rows in the table.
	 */
	public int countRows();

	/** Archived students are hidden from lists and selections but kept with their postponement history. */
	public List<Student> listArchivedStudents();

	public void setStudentArchived(String studId, boolean archived);
}

