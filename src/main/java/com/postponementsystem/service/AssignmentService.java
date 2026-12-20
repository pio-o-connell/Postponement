package com.postponementsystem.service;

import java.util.List;

import com.postponementsystem.domain.ModuleAssignment;
import com.postponementsystem.domain.ProgrammeAssignment;

/** Administrator-only management of programme coordinator and module lecturer assignments. */
public interface AssignmentService {

	List<ProgrammeAssignment> listProgrammeAssignments();

	ProgrammeAssignment getProgrammeAssignment(String programmeId);

	/** Creates or changes the coordinator of a programme. Existing postponements keep their assigned lecturer. */
	void assignProgrammeCoordinator(String programmeId, String lecturerId);

	void removeProgrammeAssignment(String programmeId);

	List<ModuleAssignment> listModuleAssignments(String programmeId);

	ModuleAssignment getModuleAssignment(int crnNumber);

	/** Creates or changes the lecturer of a module. Existing postponements keep their assigned lecturer. */
	void assignModuleLecturer(int crnNumber, String lecturerId);

	void removeModuleAssignment(int crnNumber);
}
