package com.postponementsystem.repository;

import java.util.List;

import org.springframework.stereotype.Repository;

import com.postponementsystem.domain.Semester;

@Repository
public interface SemesterDAO {
	
	/**
	 * This is the method to be used to list down all the records from the
	 * Semester table.
	 */
	public List<Semester> listSemesters();
}

