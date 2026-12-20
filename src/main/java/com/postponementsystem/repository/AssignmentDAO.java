package com.postponementsystem.repository;

import java.util.List;

import com.postponementsystem.domain.ModuleAssignment;
import com.postponementsystem.domain.ProgrammeAssignment;

/**
 * Programme coordinator and module lecturer assignments. They reuse the existing relationships
 * programme.Coord_ID and modules.Lect_ID, so each programme has one active coordinator and each module
 * one active lecturer. Existing postponements keep the lecturer they were routed to.
 */
public interface AssignmentDAO {

	List<ProgrammeAssignment> listProgrammeAssignments();

	ProgrammeAssignment getProgrammeAssignment(String programmeId);

	int setProgrammeCoordinator(String programmeId, String lecturerId);

	List<ModuleAssignment> listModuleAssignments(String programmeId);

	ModuleAssignment getModuleAssignment(int crnNumber);

	int setModuleLecturer(int crnNumber, String lecturerId);
}
