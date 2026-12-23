package com.postponementsystem.service;

import java.util.List;

import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.repository.LecturerDAO;

public interface LecturerService {
	
	/**
	 * This is the method to be used to connect up with the LecturerDAO
	 */
	public void setLecturerDAO(LecturerDAO lecturerDAO);

	/**
	 * This is the method to be used to create a record in the Lecturer table.
	 */

	public void createLecturer(String lectId, String firstName,
			String lastName, String email);

	/**
	 * This is the method to be used to update a lecturer record.
	 */
	public void updateLecturer(String id, String firstname, String lastname,
			String email);
	
	/**
	 * This is the method to be used to update a lecturer record, last name only
	 */
	public void updateLecturer(String id, String lastname);

	/**
	 * This is the method to be used to delete a record from the Student table
	 * corresponding to a passed Student ID.
	 */
	/**
	 * This is the method to be used to delete a record from the Lecturer table.
	 */
	public void deleteLecturer(String lectId);

	/**
	 * This is the method to be used to create multiple lecturers.
	 */
	public void createMultipleLecturers(final List<Lecturer> lecturers);

	/**
	 * This is the method to be used to delete multiple lecturers.
	 */
	public void deleteMultipleLecturers(final List<Lecturer> lecturers);
	
	/**
	 * This is the method to be used to get a specific Lecturer.
	 */
	public Lecturer getLecturer(String id);

	/**
	 * This is the method to be used to list down all the records from the
	 * Lecturer table.
	 */
	public List<Lecturer> listLecturers();

	public PagedResult<Lecturer> listLecturers(boolean archived, int page, int pageSize);

	public List<Lecturer> listArchivedLecturers();

	/**
	 * Deletes the lecturer, or archives the lecturer when postponement records reference them. Either way the lecturer
	 * is unassigned from modules and programmes. Returns true if archived.
	 */
	public boolean removeLecturer(String lectId);

	public void restoreLecturer(String lectId);
}

