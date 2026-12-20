package com.postponementsystem.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import com.postponementsystem.domain.ModuleAssignment;
import com.postponementsystem.domain.ProgrammeAssignment;
import com.postponementsystem.service.AssignmentService;
import com.postponementsystem.service.LecturerService;
import com.postponementsystem.service.ProgrammeService;

/**
 * Administrator-only management of programme coordinator and module lecturer assignments.
 * Changing an assignment affects new applications only; existing postponements keep their lecturer.
 */
@Controller
@RequestMapping("/admin/assignments")
public class AssignmentController {

	@Autowired
	AssignmentService assignmentService;
	@Autowired
	LecturerService lecturerService;
	@Autowired
	ProgrammeService programmeService;

	@RequestMapping(method = RequestMethod.GET)
	public String assignments(@RequestParam(value = "programme", required = false) String programme,
			ModelMap model) {
		java.util.List<ProgrammeAssignment> programmeAssignments = assignmentService.listProgrammeAssignments();
		java.util.List<ModuleAssignment> moduleAssignments = assignmentService.listModuleAssignments(programme);
		int unassignedProgrammes = 0;
		for (ProgrammeAssignment assignment : programmeAssignments) {
			if (!assignment.isAssigned()) {
				unassignedProgrammes++;
			}
		}
		int unassignedModules = 0;
		java.util.List<ModuleAssignment> allModules = assignmentService.listModuleAssignments(null);
		for (ModuleAssignment assignment : allModules) {
			if (!assignment.isAssigned()) {
				unassignedModules++;
			}
		}
		model.addAttribute("allModuleAssignments", allModules);
		model.addAttribute("programmeAssignments", programmeAssignments);
		model.addAttribute("moduleAssignments", moduleAssignments);
		model.addAttribute("lecturers", lecturerService.listLecturers());
		model.addAttribute("selectedProgramme", programme == null ? "" : programme);
		model.addAttribute("unassignedProgrammes", unassignedProgrammes);
		model.addAttribute("unassignedModules", unassignedModules);
		return "assignments";
	}

	@RequestMapping(value = "/programme/assign", method = RequestMethod.POST)
	public String assignProgramme(@RequestParam("programmeId") String programmeId,
			@RequestParam("lecturerId") String lecturerId, RedirectAttributes redirectAttributes) {
		try {
			assignmentService.assignProgrammeCoordinator(programmeId, lecturerId);
			redirectAttributes.addFlashAttribute("message", "The programme coordinator has been saved. "
					+ "Applications already submitted keep their assigned lecturer.");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("message", e.getMessage());
		}
		return "redirect:/admin/assignments";
	}

	@RequestMapping(value = "/programme/remove", method = RequestMethod.POST)
	public String removeProgramme(@RequestParam("programmeId") String programmeId,
			RedirectAttributes redirectAttributes) {
		try {
			assignmentService.removeProgrammeAssignment(programmeId);
			redirectAttributes.addFlashAttribute("message", "The programme assignment has been removed. "
					+ "New programme postponements cannot be submitted until a coordinator is assigned.");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("message", e.getMessage());
		}
		return "redirect:/admin/assignments";
	}

	@RequestMapping(value = "/module/assign", method = RequestMethod.POST)
	public String assignModule(@RequestParam("crn") int crn, @RequestParam("lecturerId") String lecturerId,
			@RequestParam(value = "filter", required = false) String filter, RedirectAttributes redirectAttributes) {
		try {
			assignmentService.assignModuleLecturer(crn, lecturerId);
			redirectAttributes.addFlashAttribute("message", "The module lecturer has been saved. "
					+ "Applications already submitted keep their assigned lecturer.");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("message", e.getMessage());
		}
		return back(filter);
	}

	@RequestMapping(value = "/module/remove", method = RequestMethod.POST)
	public String removeModule(@RequestParam("crn") int crn,
			@RequestParam(value = "filter", required = false) String filter, RedirectAttributes redirectAttributes) {
		try {
			assignmentService.removeModuleAssignment(crn);
			redirectAttributes.addFlashAttribute("message", "The module assignment has been removed. "
					+ "New postponements for this module cannot be submitted until a lecturer is assigned.");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("message", e.getMessage());
		}
		return back(filter);
	}

	private String back(String filter) {
		if (filter == null || filter.isEmpty()) {
			return "redirect:/admin/assignments";
		}
		return "redirect:" + UriComponentsBuilder.fromPath("/admin/assignments").queryParam("programme", "{p}")
				.buildAndExpand(filter).encode().toUriString();
	}
}
