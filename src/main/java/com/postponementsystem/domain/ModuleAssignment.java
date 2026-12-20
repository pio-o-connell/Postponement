package com.postponementsystem.domain;

/** A module (identified by its unique CRN) and its designated lecturer (null when unassigned). */
public class ModuleAssignment {

	private String moduleId;
	private int crnNumber;
	private String moduleName;
	private String programmeId;
	private String yearProgrammeId;
	private String lecturerId;
	private String lecturerName;

	public String getModuleId() {
		return moduleId;
	}

	public void setModuleId(String moduleId) {
		this.moduleId = moduleId;
	}

	public int getCrnNumber() {
		return crnNumber;
	}

	public void setCrnNumber(int crnNumber) {
		this.crnNumber = crnNumber;
	}

	public String getModuleName() {
		return moduleName;
	}

	public void setModuleName(String moduleName) {
		this.moduleName = moduleName;
	}

	/** The programme (code) the module belongs to, e.g. KCLDC. */
	public String getProgrammeId() {
		return programmeId;
	}

	public void setProgrammeId(String programmeId) {
		this.programmeId = programmeId;
	}

	/** The programme year record of the module's semester, e.g. KCLDC_Y4. */
	public String getYearProgrammeId() {
		return yearProgrammeId;
	}

	public void setYearProgrammeId(String yearProgrammeId) {
		this.yearProgrammeId = yearProgrammeId;
	}

	public String getLecturerId() {
		return lecturerId;
	}

	public void setLecturerId(String lecturerId) {
		this.lecturerId = lecturerId;
	}

	public String getLecturerName() {
		return lecturerName;
	}

	public void setLecturerName(String lecturerName) {
		this.lecturerName = lecturerName;
	}

	public boolean isAssigned() {
		return lecturerId != null && !lecturerId.trim().isEmpty();
	}
}
