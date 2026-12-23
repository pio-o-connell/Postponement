package com.postponementsystem.service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.PostponementHistory;
import com.postponementsystem.domain.ProgrammeApplication;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.repository.PostponementDAO;

public interface PostponementService {
	/**
	 * This is the method to be used to connect up with the PostponementDAO
	 */
	public void setPostponementDAO(PostponementDAO postponementDAO);

	/**
	 * This is the method to be used to create a Postponement entry and return the
	 * id generated.
	 */
	public int createPostponementGetId(String studentID, String lectID,
			String progID, String moduleID);

	/**
	 * This is the method to be used to create a Module Postponement.
	 */
	public void createModulePostponement(String studentId, String moduleId,
			int crnNumber);

	/**
	 * This is the method to be used to create a Programme Postponement .
	 */
	public void createProgrammePostponement(String studentId, String programmeId);

	/**
	 * This is the method to be used to delete a Postponement entry.
	 */
	public void deletePostponementById(int id);

	/**
	 * This is the method to be used to delete a Postponement based on a student ID.
	 */
	void deletePostponementsByStudentID(String studentId);

	/**
	 * This is the method to be used to delete a Postponement based on a module ID.
	 */
	void deletePostponementsByModuleID(String moduleId);

	/**
	 * This is the method to be retrieve a Postponement based on the ID.
	 */
	public Postponement getPostponement(int id);

	String getDriveFileId(int id);

	/**
	 * This is the method to be used to list down all the records from the
	 * postponement table.
	 */
	public List<Postponement> listPostponements();

	/**
	 * This is the method to be used to list all postponements of a particular
	 * student.
	 */
	public List<Postponement> listPostponementsByStudent(String studentID);

	/**
	 * This is the method to be used to list all postponements of a particular
	 * module.
	 */
	public List<Postponement> listPostponementsByModule(String moduleID);
	
	/**
	 * This is the method to be used to list all postponements of a particular
	 * programme.
	 */
	public List<Postponement> listPostponementsByProgramme(String programmeID);

	/**
	 * This is the method to be used to list all unapproved postponements.
	 */
	public List<Postponement> listUnapprovedPostponements(String unapproved);

	/**
	 * This is the method to be used to list all unapproved postponements of a
	 * particular programme.
	 */
	public List<Postponement> listUnapprovedPostponementsByProgramme(String unapproved,
			String programmeID);

	/**
	 * This is the method to be used to list all unapproved postponements by
	 * coodinator.
	 */
	public List<Postponement> listUnapprovedPostponementsByProgrammeCoordinatorName(
			String unapproved, String firstname);

	/**
	 * This is the method to be used to list all unapproved postponements of a
	 * particular programme.
	 */
	public List<Postponement> listApprovedPostponementsByStudent(String approved,
			String studentID);

	/**
	 * Approve or reject a pending postponement as its assigned lecturer or an administrator.
	 */
	public void decidePostponement(int id, String lecturerId, String decision);

	public void decidePostponement(int id, String lecturerId, String decision, String rejectionReason);

	int submitModulePostponement(String studentId, String moduleId, int crnNumber, byte[] document, Path uploadDirectory) throws IOException;

	ArrayList<Integer> submitProgrammePostponement(String studentId, String programmeId, byte[] document, Path uploadDirectory) throws IOException;
	
	/**
	 * This is the method to be used to create a Module Postponement and return the id generated
	 */
	int createModulePostponementGetId(String studentId, String moduleId,
			int crnNumber);
	/**
	 * This is the method to be used to create a Programme Postponement and return an ArrayList of id's generated
	 */
	ArrayList<Integer> createProgrammePostponementGetId(String studentId,
			String programmeId);
	
	/**
	 *This is the method to list postponements by coordinator
	 */
	public List<Postponement> listPostponementsByCoordinatorId(String coordinatorId);
	
	/**
	 *This is the method to list unapproved postponements by coordinator
	 */
	public List<Postponement> listUnapprovedPostponementsByCoordinatorId(String coordinatorId);

	/**
	 * Student submissions: the reason is mandatory, the lecturer is derived from the module assignment and
	 * the application limits (three module postponements, one programme postponement) are enforced.
	 */
	int submitModulePostponement(String studentId, String moduleId, int crnNumber, String reason, byte[] document,
			Path uploadDirectory) throws IOException;

	ArrayList<Integer> submitProgrammePostponement(String studentId, String programmeId, String reason,
			byte[] document, Path uploadDirectory) throws IOException;

	/**
	 * One notification per lecturer assigned to a module of the given just-submitted applications, listing only
	 * that lecturer's modules. Programme coordinators and other lecturers are not included.
	 */
	List<com.postponementsystem.domain.LecturerNotification> listLecturerNotifications(
			java.util.Collection<Integer> postponementIds);

	/** Administrative creation: routed automatically; no document is uploaded and limits are not applied. */
	ArrayList<Integer> createAdministrativePostponement(String studentId, String moduleId, int crnNumber,
			boolean programmePostponement, String programmeId, String reason);

	Postponement getPostponementDetail(int id);

	/** Returns the postponement only when the authenticated user may view it; otherwise AccessDeniedException. */
	Postponement getPostponementForViewer(int id);

	List<Postponement> listPostponementDetails(boolean includeArchived);

	PagedResult<Postponement> listPostponementDetails(boolean includeArchived, int page, int pageSize);

	List<Postponement> listPostponementDetailsByStudent(String studentId);

	PagedResult<Postponement> listModuleApplicationsByStudent(String studentId, int page, int pageSize);

	List<Postponement> listPendingPostponementDetailsByLecturer(String lecturerId);

	PagedResult<Postponement> listPendingPostponementDetailsByLecturer(String lecturerId, int page, int pageSize);

	List<Postponement> listProcessedPostponementDetailsByLecturer(String lecturerId);

	PagedResult<Postponement> listProcessedPostponementDetailsByLecturer(String lecturerId, int page, int pageSize);

	ProgrammeApplication getProgrammeApplication(int groupId);

	/** Returns the grouped application only to its student, its programme coordinator or an administrator. */
	ProgrammeApplication getProgrammeApplicationForViewer(int groupId);

	List<ProgrammeApplication> listProgrammeApplicationsByStudent(String studentId);

	PagedResult<ProgrammeApplication> listProgrammeApplicationsByStudent(String studentId, int page, int pageSize);

	List<ProgrammeApplication> listProgrammeApplicationsByCoordinator(String coordinatorId);

	PagedResult<ProgrammeApplication> listProgrammeApplicationsByCoordinator(
			String coordinatorId, int page, int pageSize);
	List<PostponementHistory> listHistory(int postponementId);

	/** A student withdraws one of their own pending module applications. */
	void withdrawPostponement(int id);

	/** A student withdraws the still-pending module records of their own programme application. */
	void withdrawProgrammeApplication(int groupId);

	/** Administrator only. The pending or decided status is unchanged; the change is recorded in the history. */
	void reassignPostponement(int id, String newLecturerId, String reason);

	/**
	 * Administrator only. Corrects the reason and/or the recorded decision. A correction reason is
	 * mandatory when the decision is changed and the previous decision is preserved in the history.
	 */
	void correctPostponement(int id, String reason, String approval, String rejectionReason, String correctionReason);

	/** Administrator only. Controlled deletion: the record is archived, never physically deleted. */
	void archivePostponement(int id, String reason);

	void restorePostponement(int id);

	/** Administrator only: changes the programme coordinator who has oversight of a grouped application. */
	void reassignProgrammeCoordinator(int groupId, String newCoordinatorId, String reason);

	List<com.postponementsystem.domain.RegistrationChoice> listRegistrationChoices();

}

