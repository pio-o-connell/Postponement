package com.postponementsystem.repository;

import java.util.List;

import org.springframework.stereotype.Repository;

import com.postponementsystem.domain.Module;
import com.postponementsystem.domain.Registration;

@Repository
public interface ModuleDAO {

	/**
	 * This is the method to be used to create a record in the Module table.
	 */

	public void createModule(String moduleId, int crnNumber, String name,
			String lectId, String semesterId);

	/**
	 * This is the method to be used to update a record in the Module table.
	 */

	public void updateModuleName(String id, int crn, String name);

	/**
	 * This is the method to be used to delete a record from the Module table
	 * corresponding to a passed Module ID and CRN.
	 */
	public void deleteModule(String moduleId, int crnNumber);

	/**
	 * This is the method to be used to create multiple Modules.
	 */
	public void createMultipleModules(final List<Module> modules);

	/**
	 * This is the method to be used to list down a record from the Module table
	 * corresponding to a passed Module ID and CRN.
	 */
	public Module getModule(String moduleId, int crnNumber);
	
	/**
	 * This is the method to be used to list down a record from the Module table
	 * corresponding to a passed Module Name and CRN.
	 */
	public Module getModuleByName(String name, int crnNumber);

	/**
	 * This is the method to be used to list all the modules corresponding to a
	 * Student ID.
	 */
	public List<Module> listStudentModules(String studId);

	public List<Registration> listStudentRegistrations(String studId);

	public List<Registration> listStudentRegistrationsForStudents(List<String> studentIds);

	public List<Module> listActiveModulesByProgramme(String programmeId);

	public void replaceStudentRegistrations(String studId, String programmeId, List<Integer> crns,
			boolean confirmed);

	/**
	 * This is the method to be used to list all the modules corresponding to a
	 * Lecturer ID.
	 */
	public List<Module> listModulesByLecturer(String lectId);
	
	/**
	 * This is the method to be used to list all the modules corresponding to a
	 * Module ID.
	 */
	public List<Module> listModulesById(String moduleId);

	/**
	 * This is the method to be used to list down all the records from the
	 * Module table.
	 */
	public List<Module> listModules();

	public List<Module> listModules(boolean includeArchived, int offset, int limit);

	public long countModules(boolean includeArchived);

	/**
	 * This is the method to be used to register a student for a specfic module.
	 */
	public void registerStudentForModule(String studId, int crnNumber);

	/**
	 * This is the method used to count the rows in the table.
	 */
	public int countRows();

	public List<Module> listArchivedModules();

	public void setModuleArchived(String moduleId, int crnNumber, boolean archived);
	
	/**
	 * This is the method to list modules a student is registered for
	 */
	public List<Module> listModulesByStudentId(String studId);

	/** Updates the name, lecturer and semester of a module identified by its module id and CRN. */
	public void updateModule(String moduleId, int crnNumber, String name, String lectId, String semesterId);

	/** CRNs are unique, so a module can be identified by CRN alone. */
	public Module getModuleByCrn(int crnNumber);
}

