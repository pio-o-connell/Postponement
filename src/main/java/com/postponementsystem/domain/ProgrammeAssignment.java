package com.postponementsystem.domain;

/**
 * A programme and its designated coordinator. A programme groups the year records of one programme code
 * (for example KCLDC_Y1..KCLDC_Y4 form the programme KCLDC), so one coordinator covers every year.
 */
public class ProgrammeAssignment {

	private String programmeId;
	private String coordinatorId;
	private String coordinatorName;
	private int yearCount;
	private boolean mixed;

	/** The programme code shared by the year records, e.g. KCLDC for KCLDC_Y4. */
	public static String programmeOf(String yearProgrammeId) {
		return yearProgrammeId == null ? null : yearProgrammeId.replaceAll("_Y\\d+$", "");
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

	public int getYearCount() {
		return yearCount;
	}

	public void setYearCount(int yearCount) {
		this.yearCount = yearCount;
	}

	/** True when the year records of the programme currently have different (or partly missing) coordinators. */
	public boolean isMixed() {
		return mixed;
	}

	public void setMixed(boolean mixed) {
		this.mixed = mixed;
	}

	/** Assigned only when every year record has the same coordinator. */
	public boolean isAssigned() {
		return !mixed && coordinatorId != null && !coordinatorId.trim().isEmpty();
	}
}
