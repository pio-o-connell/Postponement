package com.postponementsystem.domain.academic;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A reusable module definition; Module_ID is the module code shown to users. */
@Entity(name = "ModuleCatalogue")
@Table(name = "module_catalogue")
public class ModuleCatalogue {
	@Id
	@Column(name = "Module_ID")
	private String moduleId;
	@Column(name = "Module_Name")
	private String moduleName;
	@Column(name = "Description")
	private String description;
	@Column(name = "Archived_At")
	private LocalDateTime archivedAt;

	protected ModuleCatalogue() {
	}

	public ModuleCatalogue(String moduleId, String moduleName) {
		this.moduleId = moduleId;
		this.moduleName = moduleName;
	}

	public String getModuleId() { return moduleId; }
	public String getModuleName() { return moduleName; }
	public String getDescription() { return description; }
	public LocalDateTime getArchivedAt() { return archivedAt; }
}
