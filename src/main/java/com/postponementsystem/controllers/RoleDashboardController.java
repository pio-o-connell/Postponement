package com.postponementsystem.controllers;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.Programme;
import com.postponementsystem.domain.ProgrammeApplication;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.service.PostponementService;
import com.postponementsystem.service.LecturerService;
import com.postponementsystem.service.ModuleService;
import com.postponementsystem.service.ProgrammeService;

@Controller
public class RoleDashboardController {

	@Autowired
	private PostponementService postponementService;
	@Autowired
	private LecturerService lecturerService;
	@Autowired
	private ModuleService moduleService;
	@Autowired
	private ProgrammeService programmeService;

	@Autowired
	private com.postponementsystem.service.StudentService studentService;
	@Autowired
	private com.postponementsystem.service.AcademicStructureService academicService;

	@RequestMapping(value = "/student/dashboard", method = RequestMethod.GET)
	public String studentDashboard(Principal principal, ModelMap model) {
		requirePrincipal(principal);
		String studentId = principal.getName();
		com.postponementsystem.domain.Student student = studentService.getStudent(studentId);
		if (student != null) {
			model.addAttribute("studentName", student.getFirstName() + " " + student.getLastName());
		}
		model.addAttribute("studentId", studentId);
		model.addAttribute("enrolments", academicService.enrolmentsFor(List.of(studentId)));
		model.addAttribute("offerings", academicService.registeredOfferings(studentId));
		List<Postponement> applications = postponementService.listPostponementDetailsByStudent(studentId);
		long pending = applications.stream().filter(p -> "Pending".equals(p.getStatusLabel())).count();
		model.addAttribute("pendingApplications", pending);
		model.addAttribute("recentDecisions", applications.stream()
				.filter(p -> "Approved".equals(p.getStatusLabel()) || "Rejected".equals(p.getStatusLabel()))
				.limit(5).toList());
		return "studentDashboard";
	}

	@Autowired
	private com.postponementsystem.service.AcademicStructureService lecturerAcademicService;

	@RequestMapping(value = "/lecturer/dashboard", method = RequestMethod.GET)
	public String lecturerDashboard(Principal principal, ModelMap model) {
		requirePrincipal(principal);
		String lecturerId = principal.getName();
		Lecturer lecturer = lecturerService.getLecturer(lecturerId);
		if (lecturer != null) {
			model.addAttribute("lecturerName", lecturer.getFirstName() + " " + lecturer.getLastName());
		}
		model.addAttribute("lecturerId", lecturerId);
		model.addAttribute("offeringGroups", com.postponementsystem.service.AcademicStructureService
				.groupBySemester(lecturerAcademicService.offeringsForLecturer(lecturerId)));
		model.addAttribute("coordinatedProgrammes", lecturerAcademicService.coordinatedProgrammes(lecturerId));
		model.addAttribute("pendingCount",
				postponementService.listPendingPostponementDetailsByLecturer(lecturerId, 0).getTotalElements());
		return "lecturerDashboard";
	}

	@RequestMapping(value = "/lecturer/pending", method = RequestMethod.GET)
	public String pendingPostponements(Principal principal,
			@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			@RequestParam(value = "oversightPage", required = false, defaultValue = "0") int oversightPage,
			ModelMap model) {
		requirePrincipal(principal);
		PagedResult<Postponement> postponementPage = postponementService
				.listPendingPostponementDetailsByLecturer(principal.getName(), page);
		model.addAttribute("postponementPage", postponementPage);
		model.addAttribute("postponements", postponementPage.getContent());
		model.addAttribute("offeringByCrn", lecturerAcademicService.offeringsByCrn(
				postponementPage.getContent().stream().map(Postponement::getCrn).toList()));
		model.addAttribute("processedView", Boolean.FALSE);
		PagedResult<ProgrammeApplication> oversightApplicationPage = postponementService
				.listProgrammeApplicationsByCoordinator(principal.getName(), oversightPage);
		model.addAttribute("oversightApplicationPage", oversightApplicationPage);
		model.addAttribute("oversightApplications", oversightApplicationPage.getContent());
		return "lecturerPostponements";
	}

	@RequestMapping(value = "/lecturer/processed", method = RequestMethod.GET)
	public String processedPostponements(Principal principal,
			@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			ModelMap model) {
		requirePrincipal(principal);
		PagedResult<Postponement> postponementPage = postponementService
				.listProcessedPostponementDetailsByLecturer(principal.getName(), page);
		model.addAttribute("postponementPage", postponementPage);
		model.addAttribute("postponements", postponementPage.getContent());
		model.addAttribute("offeringByCrn", lecturerAcademicService.offeringsByCrn(
				postponementPage.getContent().stream().map(Postponement::getCrn).toList()));
		model.addAttribute("processedView", Boolean.TRUE);
		return "lecturerPostponements";
	}

	/** Read-only grouped programme application for its programme coordinator (oversight). */
	@RequestMapping(value = "/lecturer/applications/group/{groupId}", method = RequestMethod.GET)
	public String programmeApplicationOversight(@PathVariable int groupId, Principal principal, ModelMap model) {
		requirePrincipal(principal);
		ProgrammeApplication application = postponementService.getProgrammeApplicationForViewer(groupId);
		model.addAttribute("application", application);
		model.addAttribute("offeringByCrn", lecturerAcademicService.offeringsByCrn(
				application.getModules().stream().map(Postponement::getCrn).toList()));
		model.addAttribute("lecturerView", Boolean.TRUE);
		return "programmeApplicationDetail";
	}

	@RequestMapping(value = "/lecturer/profile", method = RequestMethod.GET)
	public String lecturerProfile(Principal principal, ModelMap model) {
		requirePrincipal(principal);
		Lecturer lecturer = lecturerService.getLecturer(principal.getName());
		model.addAttribute("lecturer", lecturer);
		model.addAttribute("assignedModules", moduleService.listModulesByLecturer(principal.getName()));
		List<Programme> coordinated = new ArrayList<Programme>();
		for (Programme programme : programmeService.listProgrammes()) {
			if (principal.getName().equals(programme.getCoordinatorId())) {
				coordinated.add(programme);
			}
		}
		model.addAttribute("coordinatedProgrammes", coordinated);
		return "lecturerProfile";
	}

	@RequestMapping(value = "/admin/dashboard", method = RequestMethod.GET)
	public String administratorDashboard() {
		return "administratorDashboard";
	}

	private void requirePrincipal(Principal principal) {
		if (principal == null || principal.getName() == null) {
			throw new AccessDeniedException("An authenticated account is required.");
		}
	}
}
