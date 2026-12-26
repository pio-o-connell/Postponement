package com.postponementsystem.domain;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;
import jakarta.validation.constraints.Size;

import org.springframework.web.multipart.MultipartFile;

/**
 * A postponement application for one module. The identifier columns (student, lecturer, programme...)
 * remain the writable attributes; the associations are read-only views of the same foreign-key columns
 * that let queries join to the student, lecturers and programme. The module is referenced by Module_ID
 * only because the modules primary key is (Module_ID, CRN) and the CRN is optional on older rows.
 */
@Entity
@Table(name = "postponements")
public class Postponement {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Pos_ID")
	private int posId;
	@Version
	@Column(name = "Version", nullable = false)
	private Long version;
	@Size(min=2, max=12, message="Student id must be not less than two and not more than 12 characters")
	@Column(name = "Student_ID", nullable = false)
	private String studentId;
	@Column(name = "Lect_ID", nullable = false)
	private String lectId;
	@Column(name = "Programme_ID", nullable = false)
	private String programmeId;
	@Column(name = "Module_ID", nullable = false)
	private String moduleId;
	@Column(name = "Approved", nullable = false)
	private String approval;
	@Column(name = "Decision_Lect_ID")
	private String decisionLecturerId;
	@Column(name = "Rejection_Reason")
	private String rejectionReason;
	@Transient
	private MultipartFile file;
	@Column(name = "Application_Type", nullable = false)
	private String applicationType = "MODULE";
	@Column(name = "Group_ID")
	private Integer groupId;
	/** NULL in the database for applications that were not tied to a CRN; exposed as 0 by {@link #getCrn()}. */
	@Column(name = "CRN")
	private Integer crnValue;
	@Column(name = "Reason")
	private String reason;
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Submitted_At")
	private Date submittedAt;
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Document_Received_At")
	private Date documentReceivedAt;
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Decision_At")
	private Date decisionAt;
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Withdrawn_At")
	private Date withdrawnAt;
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Archived_At")
	private Date archivedAt;
	@Column(name = "Archived_By")
	private String archivedBy;
	@Transient
	private String studentName;
	@Transient
	private String studentEmail;
	@Transient
	private String moduleName;
	@Transient
	private String lecturerName;
	@Transient
	private String decisionLecturerName;
	@Transient
	private String paymentStatus;
	@Transient
	private Long feeMinor;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Student_ID", insertable = false, updatable = false)
	private Student student;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Lect_ID", insertable = false, updatable = false)
	private Lecturer lecturer;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Decision_Lect_ID", insertable = false, updatable = false)
	private Lecturer decisionLecturer;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Programme_ID", insertable = false, updatable = false)
	private Programme programme;

	public static final String PENDING = "False";
	public static final String APPROVED = "True";
	public static final String REJECTED = "Rejected";
	public static final String WITHDRAWN = "Withdrawn";

	public Postponement() {
		// Blank Constructor
		
	}

	public long getVersion() {
		return version;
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

	/** A new application is pending unless a state was set explicitly (the column has no default in JPA). */
	@PrePersist
	void defaultApproval() {
		if (approval == null) {
			approval = PENDING;
		}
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

	public String getPaymentStatus() {
		return paymentStatus;
	}

	public void setPaymentStatus(String paymentStatus) {
		this.paymentStatus = paymentStatus;
	}

	public Long getFeeMinor() {
		return feeMinor;
	}

	public void setFeeMinor(Long feeMinor) {
		this.feeMinor = feeMinor;
	}

	public boolean isPaid() {
		return "SUCCEEDED".equalsIgnoreCase(paymentStatus);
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
		return crnValue == null ? 0 : crnValue.intValue();
	}

	public void setCrn(int crn) {
		this.crnValue = crn > 0 ? Integer.valueOf(crn) : null;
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

	/** Read-only association to the applicant (lazy). */
	public Student getStudent() {
		return student;
	}

	/** Read-only association to the lecturer the application is routed to (lazy). */
	public Lecturer getLecturer() {
		return lecturer;
	}

	/** Read-only association to the lecturer who decided the application (lazy; null while undecided). */
	public Lecturer getDecisionLecturer() {
		return decisionLecturer;
	}

	/** Read-only association to the programme year record (lazy). */
	public Programme getProgramme() {
		return programme;
	}

}

