package com.postponementsystem.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.postponementsystem.domain.Postponement;

@Repository
public interface PostponementDAO {
	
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

	/** Serialize a student's submission checks until the surrounding transaction finishes. */
	void lockStudentForSubmission(String studentId);

	boolean hasPendingModulePostponement(String studentId, String moduleId, int crnNumber);

	boolean hasPendingProgrammePostponement(String studentId, String programmeId);
	boolean isPayableApplication(String applicationType, long applicationId, String studentId);
	boolean applicationBelongsToStudent(String applicationType, long applicationId, String studentId);

	/**
	 * This is the method to be used to list all postponements of a particular
	 * programme.
	 */
	public List<Postponement> listPostponementsByProgramme(String programmeID);
	
	/**
	 * This is the method to be used to list all postponements of a particular
	 * module.
	 */
	public List<Postponement> listPostponementsByModule(String moduleID);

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
	 * This is the method used to approve a module postponement.
	 */
	public int approveModulePostponement(String studId, String moduleId);

	/**
	 * This is the method used to approve a programme postponement.
	 */
	public int approveProgrammePostponement(String studId, String programmeId);
	/** 
	 * This is the method to be used to update
	 * a record into the postponement table.
	 */
	public void updatePostponement(int id, String approval);

	/**
	 * Atomically records a decision on a pending postponement.
	 */
	public int updatePostponementStatusIfPending(int id, String approval, String lectId, String rejectionReason,
			boolean administrator);

	/**
	 * This is the method used to count the rows in the table.
	 */
	public int countRows();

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
	 * Creates a module postponement routed to the module's assigned lecturer. Throws
	 * AssignmentMissingException when the module has no lecturer.
	 */
	int createModulePostponementGetId(String studentId, String moduleId, int crnNumber, String reason,
			Integer groupId);

	/**
	 * Creates one parent programme application and a routed module-level postponement for each
	 * registered module, returning the module-level identifiers.
	 */
	ArrayList<Integer> createProgrammePostponementGetId(String studentId, String programmeId, String reason);

	/** Records that the supporting document was received for the given module-level postponements. */
	void markDocumentReceived(List<Integer> postponementIds, Integer groupId);

	void setDriveFileId(int postponementId, String fileId);

	String getDriveFileId(int postponementId);

	int countActiveModulePostponements(String studentId);

	int countActiveProgrammeApplications(String studentId);

	/** Detail queries: rows include readable student, module and lecturer names. */
	Postponement getPostponementDetail(int id);

	List<Postponement> listPostponementDetails(boolean includeArchived);

	List<Postponement> listPostponementDetails(boolean includeArchived, int offset, int limit);

	long countPostponementDetails(boolean includeArchived);

	List<Postponement> listPostponementDetailsByStudent(String studentId);

	List<Postponement> listModuleApplicationsByStudent(String studentId, int offset, int limit);

	long countModuleApplicationsByStudent(String studentId);

	List<Postponement> listPendingPostponementDetailsByLecturer(String lecturerId);

	List<Postponement> listPendingPostponementDetailsByLecturer(String lecturerId, int offset, int limit);

	long countPendingPostponementDetailsByLecturer(String lecturerId);

	List<Postponement> listProcessedPostponementDetailsByLecturer(String lecturerId);

	List<Postponement> listProcessedPostponementDetailsByLecturer(String lecturerId, int offset, int limit);

	long countProcessedPostponementDetailsByLecturer(String lecturerId);

	List<Postponement> listPostponementDetailsByGroup(int groupId);

	com.postponementsystem.domain.ProgrammeApplication getProgrammeApplication(int groupId);

	List<com.postponementsystem.domain.ProgrammeApplication> listProgrammeApplicationsByStudent(String studentId);

	List<com.postponementsystem.domain.ProgrammeApplication> listProgrammeApplicationsByStudent(String studentId,
			int offset, int limit);

	long countProgrammeApplicationsByStudent(String studentId);

	List<com.postponementsystem.domain.ProgrammeApplication> listProgrammeApplicationsByCoordinator(
			String coordinatorId);

	List<com.postponementsystem.domain.ProgrammeApplication> listProgrammeApplicationsByCoordinator(
			String coordinatorId, int offset, int limit);

	long countProgrammeApplicationsByCoordinator(String coordinatorId);
	int withdrawIfPending(int id, String studentId);

	int reassignPostponement(int id, String newLecturerId, long version);

	int updatePostponementReason(int id, String reason, long version);

	int updateDecisionDetails(int id, String approval, String decisionLecturerId, String rejectionReason, long version);

	int archivePostponement(int id, String archivedBy);

	int restorePostponement(int id);

	void addHistory(int posId, String eventType, String actor, String previousValue, String newValue,
			String reason);

	List<com.postponementsystem.domain.PostponementHistory> listHistory(int posId);

	/** Counts postponement records (any state) that reference the given student, module, programme or lecturer. */
	int countPostponementsReferencingStudent(String studentId);

	int countPostponementsReferencingModule(String moduleId);

	int countPostponementsReferencingProgramme(String programmeId);

	int countPostponementsReferencingLecturer(String lecturerId);

	int updateProgrammeApplicationCoordinator(int groupId, String coordinatorId);

	List<com.postponementsystem.domain.RegistrationChoice> listRegistrationChoices();
}

