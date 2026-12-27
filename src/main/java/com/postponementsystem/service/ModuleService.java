package com.postponementsystem.service;

import java.util.List;

import com.postponementsystem.domain.Module;
import com.postponementsystem.domain.Registration;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.repository.ModuleDAO;

public interface ModuleService {

	/**
	 * This is the method to be used to cconnect up with the ModuleDAO
	 */
	public void setModuleDAO(ModuleDAO moduleDAO);
	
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

	public PagedResult<Module> listModules(boolean archived, int page);

	/**
	 * This is the method to be used to register a student for a specfic module.
	 */
	public void registerStudentForModule(String studId, int crnNumber);

		
	/**
	 * This is the method to list modules a student is registered for
	 */
	public List<Module> listModulesByStudentId(String studId);

	public void updateModule(String moduleId, int crnNumber, String name, String lectId, String semesterId);

	public Module getModuleByCrn(int crnNumber);

	public List<Module> listArchivedModules();

	/** Deletes the module, or archives it when postponement records reference it. Returns true if archived. */
	public boolean removeModule(String moduleId, int crnNumber);

	public void restoreModule(String moduleId, int crnNumber);
}

