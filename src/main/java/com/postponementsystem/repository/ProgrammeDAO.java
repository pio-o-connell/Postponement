package com.postponementsystem.repository;

import java.util.List;

import org.springframework.stereotype.Repository;

import com.postponementsystem.domain.Programme;

@Repository
public interface ProgrammeDAO {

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

	public boolean hasActiveProgrammesWithPostponementsStartingWith(String programmeId);

	public void deleteProgrammesStartingWith(String programmeId);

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

	public List<Programme> listProgrammes(boolean includeArchived, int offset, int limit);

	public long countProgrammes(boolean includeArchived);
	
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

	/**
	 * This is the method used to count the rows in the table.
	 */
	public int countRows();

	public List<Programme> listArchivedProgrammes();

	/** Archives or restores every year record of the programme code (for example KCLDC_Y1..KCLDC_Y4). */
	public void setProgrammeArchived(String programmeId, boolean archived);

	/** Updates the editable details of a programme record. */
	public void updateProgramme(String programmeId, int numYears, int progYear, String coordinatorId);
}

