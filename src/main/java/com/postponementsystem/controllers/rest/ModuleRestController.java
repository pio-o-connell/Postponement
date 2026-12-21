package com.postponementsystem.controllers.rest;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.postponementsystem.domain.Module;
import com.postponementsystem.dto.ModuleDto;
import com.postponementsystem.dto.RemovalResponse;
import com.postponementsystem.service.ModuleService;

/** Administrator REST access to modules; the CRN (unique) identifies a module offering. */
@RestController
@RequestMapping(value = "/api/modules", produces = MediaType.APPLICATION_JSON_VALUE)
public class ModuleRestController {

	@Autowired
	private ModuleService moduleService;

	@GetMapping
	public List<ModuleDto> list(@RequestParam(defaultValue = "false") boolean archived) {
		return (archived ? moduleService.listArchivedModules() : moduleService.listModules()).stream()
				.map(ModuleDto::from).toList();
	}

	@GetMapping("/{crn}")
	public ModuleDto get(@PathVariable int crn) {
		return ModuleDto.from(moduleService.getModuleByCrn(crn));
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ModuleDto> create(@Valid @RequestBody ModuleDto.Request request) {
		moduleService.createModule(request.moduleId(), request.crn(), request.name(), blankToNull(request.lecturerId()),
				request.semesterId());
		return ResponseEntity.created(URI.create("/api/modules/" + request.crn()))
				.body(ModuleDto.from(moduleService.getModuleByCrn(request.crn())));
	}

	@PutMapping(value = "/{crn}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ModuleDto update(@PathVariable int crn, @Valid @RequestBody ModuleDto.Request request) {
		Module existing = moduleService.getModuleByCrn(crn);
		moduleService.updateModule(existing.getModuleId(), crn, request.name(), blankToNull(request.lecturerId()),
				request.semesterId());
		return ModuleDto.from(moduleService.getModuleByCrn(crn));
	}

	/** Deletes the module, or archives it when postponements still reference it (the history is preserved). */
	@DeleteMapping("/{crn}")
	public ResponseEntity<?> delete(@PathVariable int crn) {
		Module existing = moduleService.getModuleByCrn(crn);
		boolean archived = moduleService.removeModule(existing.getModuleId(), crn);
		return archived ? ResponseEntity.ok(new RemovalResponse(String.valueOf(crn), true))
				: ResponseEntity.noContent().build();
	}

	@PostMapping("/{crn}/restore")
	public ModuleDto restore(@PathVariable int crn) {
		Module existing = moduleService.getModuleByCrn(crn);
		moduleService.restoreModule(existing.getModuleId(), crn);
		return ModuleDto.from(moduleService.getModuleByCrn(crn));
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value;
	}
}
