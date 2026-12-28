package com.postponementsystem.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.PostponementHistory;
import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.domain.LecturerNotification;
import com.postponementsystem.domain.ProgrammeApplication;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.exceptions.InvalidPostponementStateException;
import com.postponementsystem.repository.PostponementDAO;
import com.postponementsystem.repository.LecturerDAO;

@Service
@Transactional(readOnly = true)
public class PostponementServiceImpl implements PostponementService {

	private static final Logger logger = LoggerFactory.getLogger(PostponementServiceImpl.class);
	static final int MAX_MODULE_POSTPONEMENTS = 3;
	static final int MAX_PROGRAMME_POSTPONEMENTS = 1;
	@Autowired
	private PostponementDAO postponementDAO;
	@Autowired(required = false)
	private LecturerDAO lecturerDAO;
	@Autowired
	private GoogleDriveDocumentStorage driveStorage;
	@Autowired
	private ApplicationEventPublisher applicationEventPublisher;
	@Autowired
	private PaymentService paymentService;
	
	@Override
	public void setPostponementDAO(PostponementDAO postponementDAO) {
		this.postponementDAO = postponementDAO;

	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public int createPostponementGetId(String studentID, String lectID,
			String progID, String moduleID) {
		return postponementDAO.createPostponementGetId(studentID, lectID, progID, moduleID);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void createModulePostponement(String studentId, String moduleId,
			int crnNumber) {
		postponementDAO.createModulePostponement(studentId, moduleId, crnNumber);

	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void createProgrammePostponement(String studentId, String programmeId) {
		postponementDAO.createProgrammePostponement(studentId, programmeId);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void deletePostponementById(int id) {
		requireAdministrator();
		postponementDAO.deletePostponementById(id);

	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void deletePostponementsByStudentID(String studentId) {
		requireAdministrator();
		postponementDAO.deletePostponementsByStudentID(studentId);

	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void deletePostponementsByModuleID(String moduleId) {
		requireAdministrator();
		postponementDAO.deletePostponementsByModuleID(moduleId);
	}

	@Override
	public Postponement getPostponement(int id) {
		return postponementDAO.getPostponement(id);
	}

	@Override
	public String getDriveFileId(int id) {
		return postponementDAO.getDriveFileId(id);
	}

	@Override
	public List<Postponement> listPostponements() {
		return postponementDAO.listPostponements();
	}

	@Override
	public List<Postponement> listPostponementsByStudent(String studentID) {
		return postponementDAO.listPostponementsByStudent(studentID);
	}

	@Override
	public List<Postponement> listPostponementsByProgramme(String programmeID) {
		return postponementDAO.listPostponementsByProgramme(programmeID);
	}

	@Override
	public List<Postponement> listUnapprovedPostponements(String unapproved) {
		return postponementDAO.listUnapprovedPostponements(unapproved);
	}

	@Override
	public List<Postponement> listUnapprovedPostponementsByProgramme(String unapproved,
			String programmeID) {
		return postponementDAO.listUnapprovedPostponementsByProgramme(unapproved, programmeID);
	}

	@Override
	public List<Postponement> listUnapprovedPostponementsByProgrammeCoordinatorName(
			String unapproved, String firstname) {
		return postponementDAO.listUnapprovedPostponementsByProgrammeCoordinatorName(unapproved, firstname);
	}

	@Override
	public List<Postponement> listApprovedPostponementsByStudent(String approved,
			String studentID) {
		return postponementDAO.listApprovedPostponementsByStudent(approved, studentID);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void decidePostponement(int id, String lecturerId, String decision) {
		decidePostponement(id, lecturerId, decision, null);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void decidePostponement(int id, String lecturerId, String decision, String rejectionReason) {
		if (!"True".equalsIgnoreCase(decision) && !"Rejected".equalsIgnoreCase(decision)) {
			throw new InvalidPostponementStateException("A postponement can only be approved or rejected.");
		}

		String reason = rejectionReason == null ? null : rejectionReason.trim();
		if (reason != null && reason.isEmpty()) {
			reason = null;
		}
		if (reason != null && reason.length() > 1000) {
			throw new InvalidPostponementStateException("The rejection reason must not exceed 1000 characters.");
		}
		if (reason != null && !"Rejected".equalsIgnoreCase(decision)) {
			throw new InvalidPostponementStateException("A rejection reason can only be supplied when rejecting a postponement.");
		}

		Postponement postponement;
		try {
			postponement = postponementDAO.getPostponement(id);
		} catch (EmptyResultDataAccessException e) {
			throw new InvalidPostponementStateException("Postponement does not exist.");
		}
		if (postponement == null) {
			throw new InvalidPostponementStateException("Postponement does not exist.");
		}
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		boolean administrator = hasAuthority(authentication, "ROLE_ADMIN");
		if (authentication == null || !authentication.isAuthenticated()
				|| !lecturerId.equals(authentication.getName())) {
			throw new InvalidPostponementStateException("The authenticated account does not match the decision maker.");
		}
		if (!administrator && (!hasAuthority(authentication, "ROLE_LECTURER")
				|| !lecturerId.equals(postponement.getLectId()))) {
			throw new InvalidPostponementStateException("Lecturer is not authorised to decide this postponement.");
		}
		if (postponement.isArchived() || !"False".equalsIgnoreCase(postponement.getApproval())) {
			throw new InvalidPostponementStateException("Postponement is no longer pending.");
		}
		boolean paid = postponement.getGroupId() == null
				? paymentService.hasSucceeded("MODULE", postponement.getPosId())
				: paymentService.hasSucceeded("PROGRAMME", postponement.getGroupId());
		if (!paid) {
			throw new InvalidPostponementStateException("A postponement cannot be decided before payment is confirmed.");
		}
		if (reason == null && "Rejected".equalsIgnoreCase(decision)) {
			throw new InvalidPostponementStateException("A reason is required when rejecting a postponement.");
		}

		String normalisedDecision = "True".equalsIgnoreCase(decision) ? "True" : "Rejected";
		int updated = postponementDAO.updatePostponementStatusIfPending(id, normalisedDecision, lecturerId, reason,
				administrator);
		if (updated != 1) {
			throw new InvalidPostponementStateException("Postponement changed before the decision could be recorded.");
		}
		postponementDAO.addHistory(id, PostponementHistory.DECIDED, lecturerId, "Pending",
				"True".equals(normalisedDecision) ? "Approved" : "Rejected", reason);
		publishNotification("application-status-changed", id, postponement.getStudentId(),
				"True".equals(normalisedDecision) ? "APPROVED" : "Rejected",
				"Your postponement application " + id + " was "
						+ ("True".equals(normalisedDecision) ? "approved." : "rejected."),
				recipients(postponement.getStudentId(), lecturerId),
				roles("ROLE_ADMIN"));
	}

	private boolean hasAuthority(Authentication authentication, String authority) {
		if (authentication == null || authentication.getAuthorities() == null) {
			return false;
		}
		for (GrantedAuthority granted : authentication.getAuthorities()) {
			if (authority.equals(granted.getAuthority())) {
				return true;
			}
		}
		return false;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public int submitModulePostponement(String studentId, String moduleId, int crnNumber,
			byte[] document, Path uploadDirectory) throws IOException {
		return submitModule(studentId, moduleId, crnNumber, null, document, uploadDirectory);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public int submitModulePostponement(String studentId, String moduleId, int crnNumber, String reason,
			byte[] document, Path uploadDirectory) throws IOException {
		return submitModule(studentId, moduleId, crnNumber, requireReason(reason), document, uploadDirectory);
	}

	private int submitModule(String studentId, String moduleId, int crnNumber, String reason,
			byte[] document, Path uploadDirectory) throws IOException {
		validateSubmissionDocument(document, uploadDirectory);
		rejectPendingModuleSubmission(studentId, moduleId, crnNumber);
		if (postponementDAO.countActiveModulePostponements(studentId) >= MAX_MODULE_POSTPONEMENTS) {
			throw new IllegalArgumentException("A maximum of " + MAX_MODULE_POSTPONEMENTS
					+ " module postponements is allowed.");
		}
		int id = postponementDAO.createModulePostponementGetId(studentId, moduleId, crnNumber, reason, null);
		paymentService.createObligation("MODULE", id, studentId);
		ArrayList<Integer> ids = new ArrayList<Integer>();
		ids.add(id);
		recordSubmission(ids, studentId, reason);
		writeDocuments(ids, document, uploadDirectory);
		postponementDAO.markDocumentReceived(ids, null);
		recordDocumentReceived(ids, studentId);
		return id;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public ArrayList<Integer> submitProgrammePostponement(String studentId, String programmeId,
			byte[] document, Path uploadDirectory) throws IOException {
		return submitProgramme(studentId, programmeId, null, document, uploadDirectory);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public ArrayList<Integer> submitProgrammePostponement(String studentId, String programmeId, String reason,
			byte[] document, Path uploadDirectory) throws IOException {
		return submitProgramme(studentId, programmeId, requireReason(reason), document, uploadDirectory);
	}

	private ArrayList<Integer> submitProgramme(String studentId, String programmeId, String reason,
			byte[] document, Path uploadDirectory) throws IOException {
		validateSubmissionDocument(document, uploadDirectory);
		rejectPendingProgrammeSubmission(studentId, programmeId);
		if (postponementDAO.countActiveProgrammeApplications(studentId) >= MAX_PROGRAMME_POSTPONEMENTS) {
			throw new IllegalArgumentException("Only " + MAX_PROGRAMME_POSTPONEMENTS
					+ " programme postponement is allowed.");
		}
		ArrayList<Integer> ids = postponementDAO.createProgrammePostponementGetId(studentId, programmeId, reason);
		if (ids.isEmpty()) {
			throw new IllegalArgumentException("No modules are registered for this student and programme.");
		}
		Integer groupId = postponementDAO.getPostponement(ids.get(0)).getGroupId();
		paymentService.createObligation("PROGRAMME", groupId, studentId);
		recordSubmission(ids, studentId, reason);
		writeDocuments(ids, document, uploadDirectory);
		postponementDAO.markDocumentReceived(ids, groupId);
		recordDocumentReceived(ids, studentId);
		return ids;
	}

	private String requireReason(String reason) {
		String trimmed = reason == null ? "" : reason.trim();
		if (trimmed.isEmpty()) {
			throw new IllegalArgumentException("The reason for the postponement is required.");
		}
		if (trimmed.length() > 1000) {
			throw new IllegalArgumentException("The reason must not exceed 1000 characters.");
		}
		return trimmed;
	}

	private void recordSubmission(List<Integer> ids, String actor, String reason) {
		for (Integer id : ids) {
			Postponement created = postponementDAO.getPostponement(id);
			postponementDAO.addHistory(id, PostponementHistory.SUBMITTED, actor, null,
					"Assigned to " + lecturerLabel(created.getLectId()), reason);
		}
	}

	private void publishSubmissionNotifications(List<Integer> ids) {
		for (Integer id : ids) {
			Postponement created = postponementDAO.getPostponement(id);
			publishNotification("application-submitted", id, created.getStudentId(), "PENDING",
					"A new postponement application " + id + " was submitted.",
					recipients(created.getLectId()),
					roles("ROLE_ADMIN"));
		}
	}

	private void publishNotification(String eventType, Integer applicationId, String studentId,
			String status, String message, Set<String> recipients, Set<String> roles) {
		applicationEventPublisher.publishEvent(new PostponementNotificationEvent(
				this, eventType, applicationId, studentId, status, message, recipients, roles));
	}

	private Set<String> recipients(String... usernames) {
		Set<String> result = new HashSet<String>();
		for (String username : usernames) {
			if (username != null && !username.isBlank()) {
				result.add(username);
			}
		}
		return result;
	}

	private Set<String> roles(String... authorities) {
		Set<String> result = new HashSet<String>();
		for (String authority : authorities) {
			result.add(authority);
		}
		return result;
	}

	private void recordDocumentReceived(List<Integer> ids, String actor) {
		for (Integer id : ids) {
			postponementDAO.addHistory(id, PostponementHistory.DOCUMENT_RECEIVED, actor, null, null, null);
		}
	}

	@Override
	public List<LecturerNotification> listLecturerNotifications(java.util.Collection<Integer> postponementIds) {
		java.util.Map<String, LecturerNotification> byLecturer = new java.util.LinkedHashMap<String, LecturerNotification>();
		if (lecturerDAO == null) {
			throw new IllegalStateException("Lecturer repository is unavailable.");
		}
		for (Integer id : postponementIds) {
			Postponement postponement = postponementDAO.getPostponementDetail(id);
			if (postponement.getLectId() == null) {
				throw new IllegalStateException("No lecturer is assigned to postponement " + id);
			}
			LecturerNotification notification = byLecturer.get(postponement.getLectId());
			if (notification == null) {
				Lecturer lecturer;
				try {
					lecturer = lecturerDAO.getLecturer(postponement.getLectId());
				} catch (EmptyResultDataAccessException e) {
					throw new IllegalStateException("Assigned lecturer not found: " + postponement.getLectId(), e);
				}
				notification = new LecturerNotification(lecturer, postponement.getStudentId(),
						postponement.getStudentName() == null ? postponement.getStudentId() : postponement.getStudentName(),
						postponement.getApplicationType(), postponement.getProgrammeId(), postponement.getSubmittedAt());
				byLecturer.put(postponement.getLectId(), notification);
			}
			notification.getModuleNames().add(postponement.getModuleName() == null
					? postponement.getModuleId() : postponement.getModuleName());
		}
		return new ArrayList<LecturerNotification>(byLecturer.values());
	}

	private String lecturerLabel(String lecturerId) {
		if (lecturerId == null) {
			return "(none)";
		}
		if (lecturerDAO != null) {
			try {
				Lecturer lecturer = lecturerDAO.getLecturer(lecturerId);
				return lecturer.getFirstName() + " " + lecturer.getLastName() + " (" + lecturerId + ")";
			} catch (EmptyResultDataAccessException e) {
				return lecturerId;
			}
		}
		return lecturerId;
	}

	private void rejectPendingModuleSubmission(String studentId, String moduleId, int crnNumber) {
		postponementDAO.lockStudentForSubmission(studentId);
		if (postponementDAO.hasPendingModulePostponement(studentId, moduleId, crnNumber)) {
			throw new IllegalArgumentException("A pending module postponement or programme postponement already exists.");
		}
	}

	private void rejectPendingProgrammeSubmission(String studentId, String programmeId) {
		postponementDAO.lockStudentForSubmission(studentId);
		if (postponementDAO.hasPendingProgrammePostponement(studentId, programmeId)) {
			throw new IllegalArgumentException("A pending programme postponement already exists.");
		}
	}

	private void validateSubmissionDocument(byte[] document, Path uploadDirectory) {
		if (document == null || document.length == 0 || (uploadDirectory == null && !driveStorage.isEnabled())) {
			throw new IllegalArgumentException("A supporting document and upload directory are required.");
		}
	}

	private void writeDocuments(List<Integer> ids, byte[] document, Path uploadDirectory) throws IOException {
		if (driveStorage.isEnabled()) {
			writeDriveDocuments(ids, document);
			return;
		}
		final List<Path> createdFiles = new ArrayList<Path>();
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status == TransactionSynchronization.STATUS_ROLLED_BACK) {
					for (Path file : createdFiles) {
						try {
							Files.deleteIfExists(file);
						} catch (IOException e) {
							logger.error("Could not remove a document after postponement rollback: " + file, e);
						}
					}
				} else if (status != TransactionSynchronization.STATUS_COMMITTED) {
					logger.error("Postponement transaction outcome is unknown; inspect uploaded documents: " + createdFiles);
				}
			}
		});
		Files.createDirectories(uploadDirectory);
		for (Integer id : ids) {
			Path file = uploadDirectory.resolve(id + ".pdf");
			Files.createFile(file);
			createdFiles.add(file);
			Files.write(file, document, StandardOpenOption.WRITE);
		}
	}

	private void writeDriveDocuments(List<Integer> ids, byte[] document) throws IOException {
		final List<String> createdFiles = new ArrayList<String>();
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status == TransactionSynchronization.STATUS_ROLLED_BACK) {
					for (String fileId : createdFiles) {
						try {
							driveStorage.delete(fileId);
						} catch (IOException e) {
							logger.error("Could not remove a Google Drive document after postponement rollback", e);
						}
					}
				} else if (status != TransactionSynchronization.STATUS_COMMITTED) {
					logger.error("Postponement transaction outcome is unknown; inspect uploaded Google Drive documents");
				}
			}
		});
		for (Integer id : ids) {
			String fileId = driveStorage.upload(id, document);
			createdFiles.add(fileId);
			postponementDAO.setDriveFileId(id, fileId);
		}
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public int createModulePostponementGetId(String studentId, String moduleId,
			int crnNumber) {
		return postponementDAO.createModulePostponementGetId(studentId, moduleId, crnNumber);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public ArrayList<Integer> createProgrammePostponementGetId(String studentId,
			String programmeId) {
		return postponementDAO.createProgrammePostponementGetId(studentId, programmeId);
	}

	@Override
	public List<Postponement> listPostponementsByModule(String moduleID) {
		
		return postponementDAO.listPostponementsByModule(moduleID);
	}

	@Override
	public List<Postponement> listPostponementsByCoordinatorId(String coordinatorId) {
		return postponementDAO.listPostponementsByCoordinatorId(coordinatorId);
	}

	@Override
	public List<Postponement> listUnapprovedPostponementsByCoordinatorId(
			String coordinatorId) {
		return postponementDAO.listUnapprovedPostponementsByCoordinatorId(coordinatorId);
	}

	// ----- Authorisation helpers -----

	private Authentication requireAuthentication() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
			throw new AccessDeniedException("An authenticated account is required.");
		}
		return authentication;
	}

	private Authentication requireAdministrator() {
		Authentication authentication = requireAuthentication();
		if (!hasAuthority(authentication, "ROLE_ADMIN")) {
			throw new AccessDeniedException("Administrator access is required.");
		}
		return authentication;
	}

	private void requireSelfOrAdministrator(String accountName) {
		Authentication authentication = requireAuthentication();
		if (!hasAuthority(authentication, "ROLE_ADMIN") && !authentication.getName().equals(accountName)) {
			throw new AccessDeniedException("You may only view your own applications.");
		}
	}

	private boolean canView(Authentication authentication, Postponement postponement) {
		String name = authentication.getName();
		if (hasAuthority(authentication, "ROLE_ADMIN")) {
			return true;
		}
		if (hasAuthority(authentication, "ROLE_USER") && name.equals(postponement.getStudentId())) {
			return true;
		}
		if (hasAuthority(authentication, "ROLE_LECTURER")) {
			if (name.equals(postponement.getLectId()) || name.equals(postponement.getDecisionLecturerId())) {
				return true;
			}
			if (postponement.getGroupId() != null) {
				ProgrammeApplication application = postponementDAO.getProgrammeApplication(postponement.getGroupId());
				return application != null && name.equals(application.getCoordinatorId());
			}
		}
		return false;
	}

	// ----- Queries -----

	@Override
	public Postponement getPostponementDetail(int id) {
		return postponementDAO.getPostponementDetail(id);
	}

	@Override
	public Postponement getPostponementForViewer(int id) {
		Authentication authentication = requireAuthentication();
		Postponement postponement = postponementDAO.getPostponementDetail(id);
		if (postponement == null || postponement.isArchived() && !hasAuthority(authentication, "ROLE_ADMIN")
				|| !canView(authentication, postponement)) {
			throw new AccessDeniedException("You are not authorised to access this postponement.");
		}
		return postponement;
	}

	@Override
	public List<Postponement> listPostponementDetails(boolean includeArchived) {
		requireAdministrator();
		return postponementDAO.listPostponementDetails(includeArchived);
	}

	@Override
	public PagedResult<Postponement> listPostponementDetails(boolean includeArchived, int page) {
		requireAdministrator();
		int safePage = Math.max(0, page);
		int safePageSize = PagedResult.PAGE_SIZE;
		long total = postponementDAO.countPostponementDetails(includeArchived);
		int totalPages = (int) ((total + safePageSize - 1) / safePageSize);
		safePage = totalPages == 0 ? 0 : Math.min(safePage, totalPages - 1);
		return new PagedResult<Postponement>(
				postponementDAO.listPostponementDetails(includeArchived, safePage * safePageSize, safePageSize),
				safePage, safePageSize, total);
	}

	@Override
	public List<Postponement> listPostponementDetailsByStudent(String studentId) {
		requireSelfOrAdministrator(studentId);
		return postponementDAO.listPostponementDetailsByStudent(studentId);
	}

	@Override
	public PagedResult<Postponement> listModuleApplicationsByStudent(String studentId, int page) {
		requireSelfOrAdministrator(studentId);
		int safePage = Math.max(0, page);
		int safePageSize = PagedResult.PAGE_SIZE;
		long total = postponementDAO.countModuleApplicationsByStudent(studentId);
		int totalPages = (int) ((total + safePageSize - 1) / safePageSize);
		safePage = totalPages == 0 ? 0 : Math.min(safePage, totalPages - 1);
		return new PagedResult<Postponement>(
				postponementDAO.listModuleApplicationsByStudent(studentId, safePage * safePageSize, safePageSize),
				safePage, safePageSize, total);
	}

	@Override
	public List<Postponement> listPendingPostponementDetailsByLecturer(String lecturerId) {
		requireSelfOrAdministrator(lecturerId);
		return postponementDAO.listPendingPostponementDetailsByLecturer(lecturerId);
	}

	@Override
	public PagedResult<Postponement> listPendingPostponementDetailsByLecturer(String lecturerId, int page) {
		requireSelfOrAdministrator(lecturerId);
		int safePage = Math.max(0, page);
		int safePageSize = PagedResult.PAGE_SIZE;
		long total = postponementDAO.countPendingPostponementDetailsByLecturer(lecturerId);
		int totalPages = (int) ((total + safePageSize - 1) / safePageSize);
		safePage = totalPages == 0 ? 0 : Math.min(safePage, totalPages - 1);
		return new PagedResult<Postponement>(postponementDAO.listPendingPostponementDetailsByLecturer(lecturerId,
				safePage * safePageSize, safePageSize), safePage, safePageSize, total);
	}

	@Override
	public List<Postponement> listProcessedPostponementDetailsByLecturer(String lecturerId) {
		requireSelfOrAdministrator(lecturerId);
		return postponementDAO.listProcessedPostponementDetailsByLecturer(lecturerId);
	}

	@Override
	public PagedResult<Postponement> listProcessedPostponementDetailsByLecturer(String lecturerId, int page) {
		requireSelfOrAdministrator(lecturerId);
		int safePage = Math.max(0, page);
		int safePageSize = PagedResult.PAGE_SIZE;
		long total = postponementDAO.countProcessedPostponementDetailsByLecturer(lecturerId);
		int totalPages = (int) ((total + safePageSize - 1) / safePageSize);
		safePage = totalPages == 0 ? 0 : Math.min(safePage, totalPages - 1);
		return new PagedResult<Postponement>(postponementDAO.listProcessedPostponementDetailsByLecturer(lecturerId,
				safePage * safePageSize, safePageSize), safePage, safePageSize, total);
	}

	@Override
	public ProgrammeApplication getProgrammeApplication(int groupId) {
		return postponementDAO.getProgrammeApplication(groupId);
	}

	@Override
	public ProgrammeApplication getProgrammeApplicationForViewer(int groupId) {
		Authentication authentication = requireAuthentication();
		ProgrammeApplication application = postponementDAO.getProgrammeApplication(groupId);
		boolean allowed = application != null && (hasAuthority(authentication, "ROLE_ADMIN")
				|| hasAuthority(authentication, "ROLE_USER")
						&& authentication.getName().equals(application.getStudentId())
				|| hasAuthority(authentication, "ROLE_LECTURER")
						&& authentication.getName().equals(application.getCoordinatorId()));
		if (!allowed) {
			throw new AccessDeniedException("You are not authorised to access this programme application.");
		}
		return application;
	}

	@Override
	public List<ProgrammeApplication> listProgrammeApplicationsByStudent(String studentId) {
		requireSelfOrAdministrator(studentId);
		return postponementDAO.listProgrammeApplicationsByStudent(studentId);
	}

	@Override
	public PagedResult<ProgrammeApplication> listProgrammeApplicationsByStudent(String studentId, int page) {
		requireSelfOrAdministrator(studentId);
		int safePage = Math.max(0, page);
		int safePageSize = PagedResult.PAGE_SIZE;
		long total = postponementDAO.countProgrammeApplicationsByStudent(studentId);
		int totalPages = (int) ((total + safePageSize - 1) / safePageSize);
		safePage = totalPages == 0 ? 0 : Math.min(safePage, totalPages - 1);
		return new PagedResult<ProgrammeApplication>(
				postponementDAO.listProgrammeApplicationsByStudent(studentId, safePage * safePageSize, safePageSize),
				safePage, safePageSize, total);
	}

	@Override
	public List<ProgrammeApplication> listProgrammeApplicationsByCoordinator(String coordinatorId) {
		requireSelfOrAdministrator(coordinatorId);
		return postponementDAO.listProgrammeApplicationsByCoordinator(coordinatorId);
	}

	@Override
	public PagedResult<ProgrammeApplication> listProgrammeApplicationsByCoordinator(String coordinatorId, int page) {
		requireSelfOrAdministrator(coordinatorId);
		int safePage = Math.max(0, page);
		int safePageSize = PagedResult.PAGE_SIZE;
		long total = postponementDAO.countProgrammeApplicationsByCoordinator(coordinatorId);
		int totalPages = (int) ((total + safePageSize - 1) / safePageSize);
		safePage = totalPages == 0 ? 0 : Math.min(safePage, totalPages - 1);
		return new PagedResult<ProgrammeApplication>(
				postponementDAO.listProgrammeApplicationsByCoordinator(coordinatorId,
						safePage * safePageSize, safePageSize),
				safePage, safePageSize, total);
	}

	@Override
	public List<PostponementHistory> listHistory(int postponementId) {
		getPostponementForViewer(postponementId);
		return postponementDAO.listHistory(postponementId);
	}

	// ----- Student withdrawal -----

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void withdrawPostponement(int id) {
		Authentication authentication = requireAuthentication();
		if (!hasAuthority(authentication, "ROLE_USER")) {
			throw new AccessDeniedException("Only students may withdraw their applications.");
		}
		Postponement postponement = postponementDAO.getPostponement(id);
		if (postponement == null || !authentication.getName().equals(postponement.getStudentId())) {
			throw new AccessDeniedException("You may only withdraw your own applications.");
		}
		if (postponement.getGroupId() != null) {
			throw new InvalidPostponementStateException(
					"Module records of a programme application are withdrawn through the programme application.");
		}
		withdraw(id, authentication.getName());
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void withdrawProgrammeApplication(int groupId) {
		Authentication authentication = requireAuthentication();
		if (!hasAuthority(authentication, "ROLE_USER")) {
			throw new AccessDeniedException("Only students may withdraw their applications.");
		}
		ProgrammeApplication application = postponementDAO.getProgrammeApplication(groupId);
		if (application == null || !authentication.getName().equals(application.getStudentId())) {
			throw new AccessDeniedException("You may only withdraw your own applications.");
		}
		boolean any = false;
		for (Postponement module : application.getModules()) {
			if (module.isPending()) {
				withdraw(module.getPosId(), authentication.getName());
				any = true;
			}
		}
		if (!any) {
			throw new InvalidPostponementStateException("No pending module applications remain to be withdrawn.");
		}
	}

	private void withdraw(int id, String studentId) {
		if (postponementDAO.withdrawIfPending(id, studentId) != 1) {
			throw new InvalidPostponementStateException("Only pending applications can be withdrawn.");
		}
		postponementDAO.addHistory(id, PostponementHistory.WITHDRAWN, studentId, "Pending", "Withdrawn", null);
		Postponement postponed = postponementDAO.getPostponement(id);
		publishNotification("application-withdrawn", id, studentId, "WITHDRAWN",
				"Postponement application " + id + " was withdrawn.",
				recipients(postponed == null ? null : postponed.getLectId()),
				roles("ROLE_ADMIN"));
	}

	// ----- Administration -----

	@Override
	@Transactional(rollbackFor = Exception.class)
	public ArrayList<Integer> createAdministrativePostponement(String studentId, String moduleId, int crnNumber,
			boolean programmePostponement, String programmeId, String reason) {
		Authentication administrator = requireAdministrator();
		String trimmed = requireReason(reason);
		ArrayList<Integer> ids = new ArrayList<Integer>();
		if (programmePostponement) {
			rejectPendingProgrammeSubmission(studentId, programmeId);
			ids = postponementDAO.createProgrammePostponementGetId(studentId, programmeId, trimmed);
		} else {
			rejectPendingModuleSubmission(studentId, moduleId, crnNumber);
			ids.add(postponementDAO.createModulePostponementGetId(studentId, moduleId, crnNumber, trimmed, null));
		}
		if (programmePostponement) {
			Postponement first = postponementDAO.getPostponement(ids.get(0));
			paymentService.createObligation("PROGRAMME", first.getGroupId(), studentId);
		} else {
			paymentService.createObligation("MODULE", ids.get(0), studentId);
		}
		for (Integer id : ids) {
			Postponement created = postponementDAO.getPostponement(id);
			postponementDAO.addHistory(id, PostponementHistory.CREATED_BY_ADMIN, administrator.getName(), null,
					"Assigned to " + lecturerLabel(created.getLectId()), trimmed);
		}
		return ids;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void reassignPostponement(int id, String newLecturerId, String reason) {
		Authentication administrator = requireAdministrator();
		String trimmed = reason == null ? "" : reason.trim();
		if (trimmed.isEmpty()) {
			throw new IllegalArgumentException("A reason for the reassignment is required.");
		}
		if (trimmed.length() > 1000) {
			throw new IllegalArgumentException("The reason must not exceed 1000 characters.");
		}
		Postponement postponement = postponementDAO.getPostponement(id);
		if (postponement == null || postponement.isArchived()) {
			throw new InvalidPostponementStateException("Postponement does not exist.");
		}
		if (newLecturerId == null || newLecturerId.trim().isEmpty()) {
			throw new IllegalArgumentException("Select the lecturer to reassign the application to.");
		}
		try {
			lecturerDAO.getLecturer(newLecturerId);
		} catch (EmptyResultDataAccessException e) {
			throw new IllegalArgumentException("The selected lecturer does not exist.");
		}
		if (newLecturerId.equals(postponement.getLectId())) {
			throw new IllegalArgumentException("The application is already assigned to that lecturer.");
		}
		String previous = lecturerLabel(postponement.getLectId());
		requireUnchanged(postponementDAO.reassignPostponement(id, newLecturerId, postponement.getVersion()));
		postponementDAO.addHistory(id, PostponementHistory.REASSIGNED, administrator.getName(), previous,
				lecturerLabel(newLecturerId), trimmed);
		publishNotification("application-reassigned", id, postponement.getStudentId(), "PENDING",
				"Postponement application " + id + " was reassigned.",
				recipients(postponement.getStudentId(), postponement.getLectId(), newLecturerId),
				roles("ROLE_ADMIN"));
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void correctPostponement(int id, String reason, String approval, String rejectionReason,
			String correctionReason) {
		Authentication administrator = requireAdministrator();
		Postponement postponement = postponementDAO.getPostponement(id);
		if (postponement == null) {
			throw new InvalidPostponementStateException("Postponement does not exist.");
		}
		long version = postponement.getVersion();
		boolean changed = false;
		String newReason = reason == null ? null : reason.trim();
		if (newReason != null && newReason.length() > 1000) {
			throw new IllegalArgumentException("The reason must not exceed 1000 characters.");
		}
		if (newReason != null && !newReason.equals(postponement.getReason() == null ? "" : postponement.getReason())) {
			requireUnchanged(postponementDAO.updatePostponementReason(id, newReason.isEmpty() ? null : newReason,
					version));
			version++;
			changed = true;
			postponementDAO.addHistory(id, PostponementHistory.CORRECTED, administrator.getName(),
					"Student reason: " + abbreviate(postponement.getReason()),
					"Student reason: " + abbreviate(newReason), correctionReason);
		}
		if (approval != null && !approval.trim().isEmpty()) {
			String requested = normaliseApproval(approval);
			String newRejection = rejectionReason == null || rejectionReason.trim().isEmpty() ? null
					: rejectionReason.trim();
			if (newRejection != null && newRejection.length() > 1000) {
				throw new IllegalArgumentException("The rejection reason must not exceed 1000 characters.");
			}
			boolean decisionChanged = !requested.equalsIgnoreCase(postponement.getApproval())
					|| (newRejection == null ? postponement.getRejectionReason() != null
							: !newRejection.equals(postponement.getRejectionReason()));
			if (decisionChanged) {
				if (correctionReason == null || correctionReason.trim().isEmpty()) {
					throw new IllegalArgumentException("A reason is required to correct a decision.");
				}
				if (!Postponement.REJECTED.equals(requested)) {
					newRejection = null;
				} else if (newRejection == null) {
					throw new IllegalArgumentException("A rejection reason is required when the status is Rejected.");
				}
				requireUnchanged(postponementDAO.updateDecisionDetails(id, requested, administrator.getName(),
						newRejection, version));
				changed = true;
				postponementDAO.addHistory(id, PostponementHistory.CORRECTED, administrator.getName(),
						statusText(postponement.getApproval()) + decisionDetail(postponement.getRejectionReason()),
						statusText(requested) + decisionDetail(newRejection), correctionReason.trim());
			}
		}
		if (changed) {
			Postponement updated = postponementDAO.getPostponement(id);
			publishNotification("application-status-corrected", id, updated.getStudentId(),
					statusText(updated.getApproval()), "Postponement application " + id
							+ " was administratively updated.",
					recipients(updated.getStudentId(), updated.getLectId()),
					roles("ROLE_ADMIN"));
		}
	}

	private void requireUnchanged(int updated) {
		if (updated != 1) {
			throw new InvalidPostponementStateException(
					"This application has been modified by another user. Please refresh and try again.");
		}
	}

	private String normaliseApproval(String approval) {
		for (String valid : new String[] { Postponement.PENDING, Postponement.APPROVED, Postponement.REJECTED,
				Postponement.WITHDRAWN }) {
			if (valid.equalsIgnoreCase(approval.trim())) {
				return valid;
			}
		}
		throw new IllegalArgumentException("Unknown postponement status.");
	}

	private String statusText(String approval) {
		if (Postponement.APPROVED.equalsIgnoreCase(approval)) {
			return "Approved";
		}
		if (Postponement.PENDING.equalsIgnoreCase(approval)) {
			return "Pending";
		}
		return approval;
	}

	private String decisionDetail(String rejectionReason) {
		return rejectionReason == null ? "" : " (" + abbreviate(rejectionReason) + ")";
	}

	private String abbreviate(String text) {
		if (text == null) {
			return "(none)";
		}
		return text.length() > 120 ? text.substring(0, 117) + "..." : text;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void archivePostponement(int id, String reason) {
		Authentication administrator = requireAdministrator();
		if (postponementDAO.archivePostponement(id, administrator.getName()) != 1) {
			throw new InvalidPostponementStateException("Postponement does not exist or is already archived.");
		}
		postponementDAO.addHistory(id, PostponementHistory.ARCHIVED, administrator.getName(), null, null,
				reason == null || reason.trim().isEmpty() ? null : reason.trim());
		Postponement postponed = postponementDAO.getPostponement(id);
		publishNotification("application-archived", id,
				postponed == null ? null : postponed.getStudentId(), "ARCHIVED",
				"Postponement application " + id + " was archived.",
				recipients(postponed == null ? null : postponed.getLectId()),
				roles("ROLE_ADMIN"));
	}

	@Override
	public List<com.postponementsystem.domain.RegistrationChoice> listRegistrationChoices() {
		requireAdministrator();
		return postponementDAO.listRegistrationChoices();
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void reassignProgrammeCoordinator(int groupId, String newCoordinatorId, String reason) {
		Authentication administrator = requireAdministrator();
		String trimmed = reason == null ? "" : reason.trim();
		if (trimmed.isEmpty()) {
			throw new IllegalArgumentException("A reason for the reassignment is required.");
		}
		if (trimmed.length() > 1000) {
			throw new IllegalArgumentException("The reason must not exceed 1000 characters.");
		}
		ProgrammeApplication application = postponementDAO.getProgrammeApplication(groupId);
		if (application == null) {
			throw new InvalidPostponementStateException("Programme application does not exist.");
		}
		if (newCoordinatorId == null || newCoordinatorId.trim().isEmpty()) {
			throw new IllegalArgumentException("Select the lecturer to give oversight to.");
		}
		try {
			lecturerDAO.getLecturer(newCoordinatorId);
		} catch (EmptyResultDataAccessException e) {
			throw new IllegalArgumentException("The selected lecturer does not exist.");
		}
		if (newCoordinatorId.equals(application.getCoordinatorId())) {
			throw new IllegalArgumentException("That lecturer already has oversight of this application.");
		}
		String previous = "Programme coordinator " + lecturerLabel(application.getCoordinatorId());
		postponementDAO.updateProgrammeApplicationCoordinator(groupId, newCoordinatorId);
		for (Postponement module : application.getModules()) {
			postponementDAO.addHistory(module.getPosId(), PostponementHistory.REASSIGNED, administrator.getName(), previous,
					"Programme coordinator " + lecturerLabel(newCoordinatorId), trimmed);
		}
		publishNotification("application-reassigned", application.getGroupId(), application.getStudentId(),
				"PENDING", "Programme application " + application.getGroupId()
						+ " was reassigned to a different coordinator.",
				recipients(application.getCoordinatorId(), newCoordinatorId),
				roles("ROLE_ADMIN"));
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void restorePostponement(int id) {
		Authentication administrator = requireAdministrator();
		if (postponementDAO.restorePostponement(id) != 1) {
			throw new InvalidPostponementStateException("Postponement does not exist or is not archived.");
		}
		postponementDAO.addHistory(id, PostponementHistory.RESTORED, administrator.getName(), null, null, null);
		Postponement postponed = postponementDAO.getPostponement(id);
		publishNotification("application-restored", id,
				postponed == null ? null : postponed.getStudentId(), "PENDING",
				"Postponement application " + id + " was restored.",
				recipients(postponed == null ? null : postponed.getLectId()),
				roles("ROLE_ADMIN"));
	}

}

