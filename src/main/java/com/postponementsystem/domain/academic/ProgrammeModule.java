package com.postponementsystem.domain.academic;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Says that a catalogue module belongs to a programme. */
@Entity(name = "ProgrammeModule")
@Table(name = "programme_module")
public class ProgrammeModule {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "Programme_Module_ID")
	private Integer programmeModuleId;
	@Column(name = "Programme_ID")
	private String programmeId;
	@Column(name = "Module_ID")
	private String moduleId;

	protected ProgrammeModule() {
	}

	public ProgrammeModule(String programmeId, String moduleId) {
		this.programmeId = programmeId;
		this.moduleId = moduleId;
	}

	public Integer getProgrammeModuleId() { return programmeModuleId; }
	public String getProgrammeId() { return programmeId; }
	public String getModuleId() { return moduleId; }
}
