package com.postponementsystem.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.postponementsystem.domain.Module;

/** JSON view of a module offering; the CRN identifies it. */
public record ModuleDto(String moduleId, int crn, String name, String lecturerId, String semesterId,
		boolean archived) {

	public static ModuleDto from(Module m) {
		return new ModuleDto(m.getModuleId(), m.getCrnNumber(), m.getName(), m.getLectId(), m.getSemesterId(),
				m.getArchivedAt() != null);
	}

	/** Body of POST /api/modules and PUT /api/modules/{crn} (the CRN and module id in the path win on update). */
	public record Request(
			@NotBlank(message = "The module id is required")
			@Size(min = 2, max = 10, message = "Module id must be not less than two and not more than 10 characters")
			String moduleId,
			@Min(value = 1, message = "The CRN must be a positive number")
			int crn,
			@NotBlank(message = "The module name is required")
			@Size(min = 2, max = 45, message = "Module name must be not less than two and not more than 45 characters")
			String name,
			String lecturerId,
			@NotBlank(message = "The semester is required")
			String semesterId) {
	}
}
