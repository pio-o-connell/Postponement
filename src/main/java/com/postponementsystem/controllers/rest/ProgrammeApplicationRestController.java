package com.postponementsystem.controllers.rest;

import java.security.Principal;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.postponementsystem.dto.ProgrammeApplicationDto;
import com.postponementsystem.dto.ReassignmentRequest;
import com.postponementsystem.service.PostponementService;

/** REST access to programme applications (a parent record grouping the module-level postponements). */
@RestController
@RequestMapping(value = "/api/programme-applications", produces = MediaType.APPLICATION_JSON_VALUE)
public class ProgrammeApplicationRestController {

	@Autowired
	private PostponementService postponementService;

	/** The authenticated student's programme applications. */
	@GetMapping("/mine")
	public List<ProgrammeApplicationDto> mine(Principal principal) {
		return postponementService.listProgrammeApplicationsByStudent(principal.getName()).stream()
				.map(ProgrammeApplicationDto::from).toList();
	}

	/** The programme applications the authenticated lecturer oversees as programme coordinator. */
	@GetMapping("/coordinated")
	public List<ProgrammeApplicationDto> coordinated(Principal principal) {
		return postponementService.listProgrammeApplicationsByCoordinator(principal.getName()).stream()
				.map(ProgrammeApplicationDto::from).toList();
	}

	@GetMapping("/{groupId}")
	public ProgrammeApplicationDto get(@PathVariable int groupId) {
		return ProgrammeApplicationDto.from(postponementService.getProgrammeApplicationForViewer(groupId));
	}

	/** A student withdraws the still-pending module records of their own programme application. */
	@PostMapping("/{groupId}/withdrawal")
	public ProgrammeApplicationDto withdraw(@PathVariable int groupId) {
		postponementService.withdrawProgrammeApplication(groupId);
		return ProgrammeApplicationDto.from(postponementService.getProgrammeApplicationForViewer(groupId));
	}

	/** Administrator: gives another lecturer oversight of the application. */
	@PutMapping(value = "/{groupId}/coordinator", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ProgrammeApplicationDto reassignCoordinator(@PathVariable int groupId,
			@Valid @RequestBody ReassignmentRequest request) {
		postponementService.reassignProgrammeCoordinator(groupId, request.lecturerId(), request.reason());
		return ProgrammeApplicationDto.from(postponementService.getProgrammeApplicationForViewer(groupId));
	}
}
