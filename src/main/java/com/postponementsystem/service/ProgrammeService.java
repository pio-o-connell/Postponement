package com.postponementsystem.service;

import java.util.List;

import com.postponementsystem.domain.Programme;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.repository.ProgrammeDAO;

public interface ProgrammeService {
	
	/**
	 * This is the method to be used to connect up with the ProgrammeDAO
	 */
	public void setProgrammeDAO(ProgrammeDAO programmeDAO);

	/**
	 * This is the method to be used to create a record in the Programme table.
	 */
	public void createProgramme(String programmeId, int numYears,
			String coordinatorId, String startMonth);

	/**
	 * This is the method to be used to delete a record from the Programme table
	 * corresponding to a passed Programme ID.
	 */
	public  List<Programme> deleteProgramme(String programmeId);

	/**
	 * This is the method to be used to return a student's registered Programme
	 * ID.
	 */
	public String getStudentProgrammeId(String studId);

	/**
	 * This is the method to be used to list down all the records from the
	 * Programme table.
	 */
	public List<Programme> listProgrammes();

	public PagedResult<Programme> listProgrammes(boolean archived, int page, int pageSize);
	
	/**
	 * This is the method to be used to show a specific record from the
	 * Programme table.
	 */
	public Programme getProgramme(String progId);
	
	/**
	 * This is the method to be used to update a coordinators id record for a 
	 * specific Programme.
	 */
	public Programme updateProgrammeCoordinator(String progId,String coordinatorId);

	public void updateProgramme(String programmeId, int numYears, int progYear, String coordinatorId);

	public List<Programme> listArchivedProgrammes();

	/** Deletes the programme (all its year records), or archives it when postponement records reference it. */
	public boolean removeProgramme(String programmeId);

	public void restoreProgramme(String programmeId);
}

