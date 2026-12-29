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

import com.postponementsystem.dto.ModuleDto;
import com.postponementsystem.dto.RemovalResponse;
import com.postponementsystem.service.AcademicStructureService;

/** Administrator REST access to module offerings; the CRN (unique) identifies an offering. */
@RestController
@RequestMapping(value = "/api/modules", produces = MediaType.APPLICATION_JSON_VALUE)
public class ModuleRestController {

	@Autowired
	private AcademicStructureService academicService;

	@GetMapping
	public List<ModuleDto> list(@RequestParam(defaultValue = "false") boolean archived) {
		return academicService.allOfferings(archived).stream().map(ModuleDto::from).toList();
	}

	@GetMapping("/{crn}")
	public ModuleDto get(@PathVariable int crn) {
		return ModuleDto.from(academicService.offeringByCrn(crn));
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ModuleDto> create(@Valid @RequestBody ModuleDto.Request request) {
		academicService.createOffering(request.programmeCode(), request.yearNumber(), request.moduleCode(),
				request.academicYear(), request.semesterNumber(), request.crn(), blankToNull(request.lecturerId()));
		return ResponseEntity.created(URI.create("/api/modules/" + request.crn()))
				.body(ModuleDto.from(academicService.offeringByCrn(request.crn())));
	}

	@PutMapping(value = "/{crn}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ModuleDto update(@PathVariable int crn, @Valid @RequestBody ModuleDto.UpdateRequest request) {
		academicService.offeringByCrn(crn);
		academicService.updateOffering(crn, blankToNull(request.lecturerId()), request.academicYear(),
				request.semesterNumber());
		return ModuleDto.from(academicService.offeringByCrn(crn));
	}

	/** Deletes the offering, or archives it when registrations or postponements still reference it. */
	@DeleteMapping("/{crn}")
	public ResponseEntity<?> delete(@PathVariable int crn) {
		academicService.offeringByCrn(crn);
		boolean archived = academicService.removeOffering(crn);
		return archived ? ResponseEntity.ok(new RemovalResponse(String.valueOf(crn), true))
				: ResponseEntity.noContent().build();
	}

	@PostMapping("/{crn}/restore")
	public ModuleDto restore(@PathVariable int crn) {
		academicService.restoreOffering(crn);
		return ModuleDto.from(academicService.offeringByCrn(crn));
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value;
	}
}
