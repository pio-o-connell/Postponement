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

import com.postponementsystem.dto.RemovalResponse;
import com.postponementsystem.dto.StudentDto;
import com.postponementsystem.service.StudentService;

/** Administrator REST access to students. */
@RestController
@RequestMapping(value = "/api/students", produces = MediaType.APPLICATION_JSON_VALUE)
public class StudentRestController {

	@Autowired
	private StudentService studentService;

	@GetMapping
	public List<StudentDto> list(@RequestParam(defaultValue = "false") boolean archived) {
		return (archived ? studentService.listArchivedStudents() : studentService.listStudents()).stream()
				.map(StudentDto::from).toList();
	}

	@GetMapping("/{id}")
	public StudentDto get(@PathVariable String id) {
		return StudentDto.from(studentService.getStudent(id));
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<StudentDto> create(@Valid @RequestBody StudentDto.Request request) {
		studentService.createStudent(request.studentId(), request.firstName(), request.lastName(), request.email());
		return ResponseEntity.created(URI.create("/api/students/" + request.studentId()))
				.body(StudentDto.from(studentService.getStudent(request.studentId())));
	}

	@PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public StudentDto update(@PathVariable String id, @Valid @RequestBody StudentDto.Request request) {
		studentService.getStudent(id);
		studentService.updateStudent(id, request.firstName(), request.lastName(), request.email());
		return StudentDto.from(studentService.getStudent(id));
	}

	/** Deletes the student, or archives it when postponements still reference it (the history is preserved). */
	@DeleteMapping("/{id}")
	public ResponseEntity<?> delete(@PathVariable String id) {
		studentService.getStudent(id);
		boolean archived = studentService.removeStudent(id);
		return archived ? ResponseEntity.ok(new RemovalResponse(id, true)) : ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/restore")
	public StudentDto restore(@PathVariable String id) {
		studentService.getStudent(id);
		studentService.restoreStudent(id);
		return StudentDto.from(studentService.getStudent(id));
	}
}
