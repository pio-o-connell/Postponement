package com.postponementsystem.domain;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.persistence.Transient;

/**
 * A programme postponement: one parent record that groups the module-level postponements created for the
 * student's registered modules. Each module-level record keeps its own lecturer and decision.
 */
@Entity
@Table(name = "programme_application")
public class ProgrammeApplication {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Group_ID")
	private int groupId;
	@Column(name = "Student_ID", nullable = false)
	private String studentId;
	@Transient
	private String studentName;
	@Column(name = "Programme_ID", nullable = false)
	private String programmeId;
	@Column(name = "Coordinator_ID")
	private String coordinatorId;
	@Transient
	private String coordinatorName;
	@Column(name = "Reason")
	private String reason;
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Submitted_At", nullable = false)
	private Date submittedAt;
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "Document_Received_At")
	private Date documentReceivedAt;
	/** The module-level postponements of this application, loaded by the repository (not a mapped collection). */
	@Transient
	private List<Postponement> modules = new ArrayList<Postponement>();
	@Transient
	private boolean summaryCountsLoaded;
	@Transient
	private int summaryModuleCount;
	@Transient
	private int summaryApprovedCount;
	@Transient
	private int summaryPendingCount;
	@Transient
	private int summaryRejectedCount;
	@Transient
	private int summaryWithdrawnCount;
	@Transient
	private int summaryDocumentPosId;
	@Transient
	private String paymentStatus;
	@Transient
	private Long feeMinor;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Student_ID", insertable = false, updatable = false)
	private Student student;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "Coordinator_ID", insertable = false, updatable = false)
	private Lecturer coordinator;

	public int getGroupId() {
		return groupId;
	}

	public void setGroupId(int groupId) {
		this.groupId = groupId;
	}

	public String getStudentId() {
		return studentId;
	}

	public void setStudentId(String studentId) {
		this.studentId = studentId;
	}

	public String getStudentName() {
		return studentName;
	}

	public void setStudentName(String studentName) {
		this.studentName = studentName;
	}

	public String getProgrammeId() {
		return programmeId;
	}

	public void setProgrammeId(String programmeId) {
		this.programmeId = programmeId;
	}

	public String getCoordinatorId() {
		return coordinatorId;
	}

	public void setCoordinatorId(String coordinatorId) {
		this.coordinatorId = coordinatorId;
	}

	public String getCoordinatorName() {
		return coordinatorName;
	}

	public void setCoordinatorName(String coordinatorName) {
		this.coordinatorName = coordinatorName;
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

	public String getPaymentStatus() { return paymentStatus; }
	public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
	public Long getFeeMinor() { return feeMinor; }
	public void setFeeMinor(Long feeMinor) { this.feeMinor = feeMinor; }

	public List<Postponement> getModules() {
		return modules;
	}

	public void setModules(List<Postponement> modules) {
		this.modules = modules;
	}

	public boolean hasSummaryCounts() {
		return summaryCountsLoaded;
	}

	public void setSummaryCounts(int moduleCount, int approvedCount, int pendingCount, int rejectedCount,
			int withdrawnCount, int documentPosId) {
		this.summaryCountsLoaded = true;
		this.summaryModuleCount = moduleCount;
		this.summaryApprovedCount = approvedCount;
		this.summaryPendingCount = pendingCount;
		this.summaryRejectedCount = rejectedCount;
		this.summaryWithdrawnCount = withdrawnCount;
		this.summaryDocumentPosId = documentPosId;
	}

	public int getModuleCount() {
		return summaryCountsLoaded ? summaryModuleCount : modules.size();
	}

	private int count(String state) {
		if (summaryCountsLoaded) {
			if (Postponement.APPROVED.equalsIgnoreCase(state)) {
				return summaryApprovedCount;
			}
			if (Postponement.PENDING.equalsIgnoreCase(state)) {
				return summaryPendingCount;
			}
			if (Postponement.REJECTED.equalsIgnoreCase(state)) {
				return summaryRejectedCount;
			}
			if (Postponement.WITHDRAWN.equalsIgnoreCase(state)) {
				return summaryWithdrawnCount;
			}
			return 0;
		}
		int total = 0;
		for (Postponement module : modules) {
			if (state.equalsIgnoreCase(module.getApproval())) {
				total++;
			}
		}
		return total;
	}

	public int getApprovedCount() {
		return count(Postponement.APPROVED);
	}

	public int getRejectedCount() {
		return count(Postponement.REJECTED);
	}

	public int getPendingCount() {
		return count(Postponement.PENDING);
	}

	public int getWithdrawnCount() {
		return count(Postponement.WITHDRAWN);
	}

	public boolean isFullyWithdrawn() {
		return getModuleCount() > 0 && getWithdrawnCount() == getModuleCount();
	}

	/** Reflects the real module decisions: never "Approved" while any decision is outstanding. */
	public String getOverallStatus() {
		if (getModuleCount() == 0) {
			return "Pending";
		}
		if (isFullyWithdrawn()) {
			return "Withdrawn";
		}
		int active = getModuleCount() - getWithdrawnCount();
		int pending = getPendingCount();
		if (pending == active) {
			return "Pending";
		}
		if (pending > 0) {
			return "In progress";
		}
		if (getApprovedCount() == active) {
			return "Approved";
		}
		if (getRejectedCount() == active) {
			return "Rejected";
		}
		return "Decided (partly approved)";
	}

	/** The pending module records may be withdrawn only while at least one is still pending. */
	public boolean isWithdrawable() {
		return getPendingCount() > 0;
	}

	/** The identifier under which the single uploaded document is available for the whole application. */
	public int getDocumentPosId() {
		return summaryCountsLoaded ? summaryDocumentPosId : modules.isEmpty() ? 0 : modules.get(0).getPosId();
	}

	/** Read-only association to the applicant (lazy). */
	public Student getStudent() {
		return student;
	}

	/** Read-only association to the programme coordinator (lazy; null when unassigned). */
	public Lecturer getCoordinator() {
		return coordinator;
	}
}
