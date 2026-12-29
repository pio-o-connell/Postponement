package com.postponementsystem.controllers.rest;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.server.ResponseStatusException;

import com.postponementsystem.dto.ProgrammeDto;
import com.postponementsystem.dto.RemovalResponse;
import com.postponementsystem.service.AcademicStructureService;

/** Administrator REST access to programmes, identified by programme code (for example KCLDC). */
@RestController
@RequestMapping(value = "/api/programmes", produces = MediaType.APPLICATION_JSON_VALUE)
public class ProgrammeRestController {

	@Autowired
	private AcademicStructureService academicService;

	@GetMapping
	public List<ProgrammeDto> list(@RequestParam(defaultValue = "false") boolean archived) {
		return academicService.allProgrammes(archived).stream().map(ProgrammeDto::from).toList();
	}

	@GetMapping("/{code}")
	public ProgrammeDto get(@PathVariable String code) {
		return ProgrammeDto.from(find(code));
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ProgrammeDto> create(@Valid @RequestBody ProgrammeDto.CreateRequest request) {
		academicService.createProgramme(request.programmeCode(), request.programmeName(), request.numYears(),
				request.coordinatorId() == null || request.coordinatorId().isBlank() ? null : request.coordinatorId());
		return ResponseEntity.created(URI.create("/api/programmes/" + request.programmeCode()))
				.body(ProgrammeDto.from(find(request.programmeCode())));
	}

	@PutMapping(value = "/{code}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ProgrammeDto update(@PathVariable String code, @Valid @RequestBody ProgrammeDto.UpdateRequest request) {
		find(code);
		academicService.updateProgramme(code, request.programmeName(), request.numYears(),
				request.coordinatorId() == null || request.coordinatorId().isBlank() ? null : request.coordinatorId());
		return ProgrammeDto.from(find(code));
	}

	/** Deletes the programme, or archives it when offerings or students still reference it. */
	@DeleteMapping("/{code}")
	public ResponseEntity<?> delete(@PathVariable String code) {
		find(code);
		boolean archived = academicService.removeProgramme(code);
		return archived ? ResponseEntity.ok(new RemovalResponse(code, true)) : ResponseEntity.noContent().build();
	}

	@PostMapping("/{code}/restore")
	public ProgrammeDto restore(@PathVariable String code) {
		academicService.restoreProgramme(code);
		return ProgrammeDto.from(find(code));
	}

	private com.postponementsystem.dto.ProgrammeRow find(String code) {
		return academicService.programme(code).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "The selected programme does not exist."));
	}
}
