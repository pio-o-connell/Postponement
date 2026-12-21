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

import com.postponementsystem.dto.LecturerDto;
import com.postponementsystem.dto.RemovalResponse;
import com.postponementsystem.service.LecturerService;

/** Administrator REST access to lecturers. */
@RestController
@RequestMapping(value = "/api/lecturers", produces = MediaType.APPLICATION_JSON_VALUE)
public class LecturerRestController {

	@Autowired
	private LecturerService lecturerService;

	@GetMapping
	public List<LecturerDto> list(@RequestParam(defaultValue = "false") boolean archived) {
		return (archived ? lecturerService.listArchivedLecturers() : lecturerService.listLecturers()).stream()
				.map(LecturerDto::from).toList();
	}

	@GetMapping("/{id}")
	public LecturerDto get(@PathVariable String id) {
		return LecturerDto.from(lecturerService.getLecturer(id));
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<LecturerDto> create(@Valid @RequestBody LecturerDto.Request request) {
		lecturerService.createLecturer(request.lecturerId(), request.firstName(), request.lastName(),
				request.email());
		return ResponseEntity.created(URI.create("/api/lecturers/" + request.lecturerId()))
				.body(LecturerDto.from(lecturerService.getLecturer(request.lecturerId())));
	}

	@PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public LecturerDto update(@PathVariable String id, @Valid @RequestBody LecturerDto.Request request) {
		lecturerService.getLecturer(id);
		lecturerService.updateLecturer(id, request.firstName(), request.lastName(), request.email());
		return LecturerDto.from(lecturerService.getLecturer(id));
	}

	/** Deletes the lecturer, or archives it when postponements still reference it (the history is preserved). */
	@DeleteMapping("/{id}")
	public ResponseEntity<?> delete(@PathVariable String id) {
		lecturerService.getLecturer(id);
		boolean archived = lecturerService.removeLecturer(id);
		return archived ? ResponseEntity.ok(new RemovalResponse(id, true)) : ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/restore")
	public LecturerDto restore(@PathVariable String id) {
		lecturerService.getLecturer(id);
		lecturerService.restoreLecturer(id);
		return LecturerDto.from(lecturerService.getLecturer(id));
	}
}
