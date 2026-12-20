package com.postponementsystem.domain;

import java.util.Date;

import jakarta.validation.constraints.Size;

import org.springframework.web.multipart.MultipartFile;

public class Postponement {

	private int posId;
	@Size(min=2, max=12, message="Student id must be not less than two and not more than 12 characters")
	private String studentId;
	private String lectId;
	private String programmeId;
	private String moduleId;
	private String approval;
	private String decisionLecturerId;
	private String rejectionReason;
	private MultipartFile file;
	private String applicationType = "MODULE";
	private Integer groupId;
	private int crn;
	private String reason;
	private Date submittedAt;
	private Date documentReceivedAt;
	private Date decisionAt;
	private Date withdrawnAt;
	private Date archivedAt;
	private String archivedBy;
	private String studentName;
	private String studentEmail;
	private String moduleName;
	private String lecturerName;
	private String decisionLecturerName;

	public static final String PENDING = "False";
	public static final String APPROVED = "True";
	public static final String REJECTED = "Rejected";
	public static final String WITHDRAWN = "Withdrawn";

	public Postponement() {
		// Blank Constructor
		
	}

	public Postponement(int posId, String studentId, String lectId,
			String programmeId, String moduleId) {
		super();
		this.posId = posId;
		this.studentId = studentId;
		this.lectId = lectId;
		this.programmeId = programmeId;
		this.moduleId = moduleId;
	}

	public boolean isPending() {
		return PENDING.equalsIgnoreCase(approval);
	}

	public boolean isApproved() {
		return APPROVED.equalsIgnoreCase(approval);
	}

	public boolean isRejected() {
		return REJECTED.equalsIgnoreCase(approval);
	}

	public boolean isWithdrawn() {
		return WITHDRAWN.equalsIgnoreCase(approval);
	}

	public boolean isArchived() {
		return archivedAt != null;
	}

	public boolean isProgrammeApplication() {
		return groupId != null;
	}

	/** Human readable status for display. */
	public String getStatusLabel() {
		if (isArchived()) {
			return "Archived";
		}
		if (isApproved()) {
			return "Approved";
		}
		if (isRejected()) {
			return "Rejected";
		}
		if (isWithdrawn()) {
			return "Withdrawn";
		}
		return "Pending";
	}

	public String getApplicationType() {
		return applicationType;
	}

	public void setApplicationType(String applicationType) {
		this.applicationType = applicationType;
	}

	public Integer getGroupId() {
		return groupId;
	}

	public void setGroupId(Integer groupId) {
		this.groupId = groupId;
	}

	public int getCrn() {
		return crn;
	}

	public void setCrn(int crn) {
		this.crn = crn;
	}

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
	}

	public Date getSubmittedAt() {
		return submittedAt;
	}

	public void setSubmittedAt(Date submittedAt) {
		this.submittedAt = submittedAt;
	}

	public Date getDocumentReceivedAt() {
		return documentReceivedAt;
	}

	public void setDocumentReceivedAt(Date documentReceivedAt) {
		this.documentReceivedAt = documentReceivedAt;
	}

	public Date getDecisionAt() {
		return decisionAt;
	}

	public void setDecisionAt(Date decisionAt) {
		this.decisionAt = decisionAt;
	}

	public Date getWithdrawnAt() {
		return withdrawnAt;
	}

	public void setWithdrawnAt(Date withdrawnAt) {
		this.withdrawnAt = withdrawnAt;
	}

	public Date getArchivedAt() {
		return archivedAt;
	}

	public void setArchivedAt(Date archivedAt) {
		this.archivedAt = archivedAt;
	}

	public String getArchivedBy() {
		return archivedBy;
	}

	public void setArchivedBy(String archivedBy) {
		this.archivedBy = archivedBy;
	}

	public String getStudentName() {
		return studentName;
	}

	public String getStudentEmail() {
		return studentEmail;
	}

	public void setStudentEmail(String studentEmail) {
		this.studentEmail = studentEmail;
	}

	public void setStudentName(String studentName) {
		this.studentName = studentName;
	}

	public String getModuleName() {
		return moduleName;
	}

	public void setModuleName(String moduleName) {
		this.moduleName = moduleName;
	}

	public String getLecturerName() {
		return lecturerName;
	}

	public void setLecturerName(String lecturerName) {
		this.lecturerName = lecturerName;
	}

	public String getDecisionLecturerName() {
		return decisionLecturerName;
	}

	public void setDecisionLecturerName(String decisionLecturerName) {
		this.decisionLecturerName = decisionLecturerName;
	}

	public int getPosId() {
		return posId;
	}

	public void setPosId(int posId) {
		this.posId = posId;
	}

	public String getStudentId() {
		return studentId;
	}

	public void setStudentId(String studentId) {
		this.studentId = studentId;
	}

	public String getLectId() {
		return lectId;
	}

	public void setLectId(String lectId) {
		this.lectId = lectId;
	}

	public String getProgrammeId() {
		return programmeId;
	}

	public void setProgrammeId(String programmeId) {
		this.programmeId = programmeId;
	}

	public String getModuleId() {
		return moduleId;
	}

	public void setModuleId(String moduleId) {
		this.moduleId = moduleId;
	}

	public String getApproval() {
		return approval;
	}

	public void setApproval(String approval) {
		this.approval = approval;
	}

	public String getDecisionLecturerId() {
		return decisionLecturerId;
	}

	public void setDecisionLecturerId(String decisionLecturerId) {
		this.decisionLecturerId = decisionLecturerId;
	}

	public String getRejectionReason() {
		return rejectionReason;
	}

	public void setRejectionReason(String rejectionReason) {
		this.rejectionReason = rejectionReason;
	}
	
	public MultipartFile getFile() {
		return file;
	}

	public void setFile(MultipartFile file) {
		this.file = file;
	}

}

