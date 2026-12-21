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

import com.postponementsystem.dto.ProgrammeDto;
import com.postponementsystem.dto.RemovalResponse;
import com.postponementsystem.service.ProgrammeService;

/** Administrator REST access to programmes (the year records such as KCLDC_Y1 ... KCLDC_Y4). */
@RestController
@RequestMapping(value = "/api/programmes", produces = MediaType.APPLICATION_JSON_VALUE)
public class ProgrammeRestController {

	@Autowired
	private ProgrammeService programmeService;

	@GetMapping
	public List<ProgrammeDto> list(@RequestParam(defaultValue = "false") boolean archived) {
		return (archived ? programmeService.listArchivedProgrammes() : programmeService.listProgrammes()).stream()
				.map(ProgrammeDto::from).toList();
	}

	@GetMapping("/{id}")
	public ProgrammeDto get(@PathVariable String id) {
		return ProgrammeDto.from(programmeService.getProgramme(id));
	}

	/** Creates the year records and semesters of a new programme code. */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<List<ProgrammeDto>> create(@Valid @RequestBody ProgrammeDto.CreateRequest request) {
		String startMonth = request.startMonth() == null ? "Jan" : request.startMonth();
		programmeService.createProgramme(request.programmeId(), request.numYears(), request.coordinatorId(),
				startMonth);
		List<ProgrammeDto> created = programmeService.listProgrammes().stream()
				.filter(p -> p.getProgrammeId().startsWith(request.programmeId() + "_Y")).map(ProgrammeDto::from)
				.toList();
		return ResponseEntity.created(URI.create("/api/programmes/" + request.programmeId() + "_Y1")).body(created);
	}

	@PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ProgrammeDto update(@PathVariable String id, @Valid @RequestBody ProgrammeDto.UpdateRequest request) {
		programmeService.getProgramme(id);
		programmeService.updateProgramme(id, request.numYears(), request.progYear(), request.coordinatorId());
		return ProgrammeDto.from(programmeService.getProgramme(id));
	}

	/** Deletes the programme code, or archives it when postponements still reference it. */
	@DeleteMapping("/{id}")
	public ResponseEntity<?> delete(@PathVariable String id) {
		boolean archived = programmeService.removeProgramme(id);
		return archived ? ResponseEntity.ok(new RemovalResponse(id, true)) : ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/restore")
	public List<ProgrammeDto> restore(@PathVariable String id) {
		programmeService.restoreProgramme(id);
		return programmeService.listProgrammes().stream()
				.filter(p -> p.getProgrammeId().equals(id) || p.getProgrammeId().startsWith(id + "_Y"))
				.map(ProgrammeDto::from).toList();
	}
}
