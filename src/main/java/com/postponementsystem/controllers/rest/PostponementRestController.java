package com.postponementsystem.controllers.rest;

import java.net.URI;
import java.security.Principal;
import java.util.ArrayList;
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

import com.postponementsystem.dto.CreatedIdsResponse;
import com.postponementsystem.dto.DecisionRequest;
import com.postponementsystem.dto.HistoryDto;
import com.postponementsystem.dto.PostponementCorrectionRequest;
import com.postponementsystem.dto.PostponementCreateRequest;
import com.postponementsystem.dto.PostponementDto;
import com.postponementsystem.dto.ReassignmentRequest;
import com.postponementsystem.service.PostponementService;
import com.postponementsystem.service.AcademicStructureService;

/**
 * REST access to postponement applications. Every operation reuses {@link PostponementService}, which
 * performs the business rules and the per-record authorisation (student, assigned lecturer, administrator).
 */
@RestController
@RequestMapping(value = "/api/postponements", produces = MediaType.APPLICATION_JSON_VALUE)
public class PostponementRestController {

	@Autowired
	private PostponementService postponementService;
	@Autowired
	private AcademicStructureService academicService;

	/** Administrator: every postponement; archived ones only when requested. */
	@GetMapping
	public List<PostponementDto> listAll(@RequestParam(defaultValue = "false") boolean archived) {
		return postponementService.listPostponementDetails(archived).stream().map(PostponementDto::from).toList();
	}

	/** The authenticated student's own applications (module and programme records). */
	@GetMapping("/mine")
	public List<PostponementDto> mine(Principal principal) {
		return postponementService.listPostponementDetailsByStudent(principal.getName()).stream()
				.map(PostponementDto::from).toList();
	}

	/** The authenticated lecturer's undecided applications. */
	@GetMapping("/pending")
	public List<PostponementDto> pending(Principal principal) {
		return postponementService.listPendingPostponementDetailsByLecturer(principal.getName()).stream()
				.map(PostponementDto::from).toList();
	}

	/** The authenticated lecturer's decided applications. */
	@GetMapping("/processed")
	public List<PostponementDto> processed(Principal principal) {
		return postponementService.listProcessedPostponementDetailsByLecturer(principal.getName()).stream()
				.map(PostponementDto::from).toList();
	}

	@GetMapping("/{id}")
	public PostponementDto get(@PathVariable int id) {
		return PostponementDto.from(postponementService.getPostponementForViewer(id));
	}

	@GetMapping("/{id}/history")
	public List<HistoryDto> history(@PathVariable int id) {
		return postponementService.listHistory(id).stream().map(HistoryDto::from).toList();
	}

	/** Administrator: creates a module or programme postponement that is routed to the assigned lecturers. */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<CreatedIdsResponse> create(@Valid @RequestBody PostponementCreateRequest request) {
		List<Integer> ids;
		if ("PROGRAMME".equals(request.type())) {
			String programmeId = request.programmeId() != null && !request.programmeId().isBlank()
					? request.programmeId() : academicService.studentProgrammeYear(request.studentId());
			ids = postponementService.createAdministrativePostponement(request.studentId(), null, 0, true,
					programmeId, request.reason());
		} else {
			ids = postponementService.createAdministrativePostponement(request.studentId(), null, request.crn(),
					false, null, request.reason());
		}
		return ResponseEntity.created(URI.create("/api/postponements/" + ids.get(0)))
				.body(new CreatedIdsResponse(new ArrayList<Integer>(ids)));
	}

	/** The assigned lecturer (or an administrator) approves or rejects a pending application. */
	@PutMapping(value = "/{id}/decision", consumes = MediaType.APPLICATION_JSON_VALUE)
	public PostponementDto decide(@PathVariable int id, @Valid @RequestBody DecisionRequest request,
			Principal principal) {
		postponementService.decidePostponement(id, principal.getName(), request.legacyDecision(),
				request.rejectionReason());
		return PostponementDto.from(postponementService.getPostponementForViewer(id));
	}

	/** Administrator: corrects the reason and/or the recorded status; the change is kept in the history. */
	@PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public PostponementDto correct(@PathVariable int id, @Valid @RequestBody PostponementCorrectionRequest request) {
		postponementService.correctPostponement(id, request.reason(), request.legacyStatus(),
				request.rejectionReason(), request.correctionReason());
		return PostponementDto.from(postponementService.getPostponementForViewer(id));
	}

	/** Administrator: routes the application to a different lecturer. */
	@PutMapping(value = "/{id}/lecturer", consumes = MediaType.APPLICATION_JSON_VALUE)
	public PostponementDto reassign(@PathVariable int id, @Valid @RequestBody ReassignmentRequest request) {
		postponementService.reassignPostponement(id, request.lecturerId(), request.reason());
		return PostponementDto.from(postponementService.getPostponementForViewer(id));
	}

	/** A student withdraws one of their own pending module applications. */
	@PostMapping("/{id}/withdrawal")
	public PostponementDto withdraw(@PathVariable int id) {
		postponementService.withdrawPostponement(id);
		return PostponementDto.from(postponementService.getPostponementForViewer(id));
	}

	/** Administrator: controlled deletion. The record is archived and its history preserved. */
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> archive(@PathVariable int id, @RequestParam(required = false) String reason) {
		postponementService.archivePostponement(id, reason);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/restore")
	public PostponementDto restore(@PathVariable int id) {
		postponementService.restorePostponement(id);
		return PostponementDto.from(postponementService.getPostponementForViewer(id));
	}
}
