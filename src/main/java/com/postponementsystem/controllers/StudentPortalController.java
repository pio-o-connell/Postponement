package com.postponementsystem.controllers;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.Module;
import com.postponementsystem.domain.ProgrammeApplication;
import com.postponementsystem.domain.Student;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.exceptions.InvalidPostponementStateException;
import com.postponementsystem.service.PostponementService;
import com.postponementsystem.service.ModuleService;
import com.postponementsystem.service.ProgrammeService;
import com.postponementsystem.service.StudentService;

/**
 * Student portal: submit, track and withdraw applications and view the student's own profile.
 * The student's identity always comes from the authenticated account, never from request parameters.
 */
@Controller
@RequestMapping("/student")
public class StudentPortalController {

	private static final Logger logger = LoggerFactory.getLogger(StudentPortalController.class);
	private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

	@Autowired
	PostponementService postponementService;
	@Autowired
	StudentService studentService;
	@Autowired
	ProgrammeService programmeService;
	@Autowired
	ModuleService moduleService;
	@Autowired
	com.postponementsystem.service.AcademicStructureService academicService;

	@RequestMapping(value = "/submit", method = RequestMethod.GET)
	public String submit() {
		return "studentSubmit";
	}

	@RequestMapping(value = "/applications", method = RequestMethod.GET)
	public String applications(Principal principal,
			@RequestParam(value = "modulePage", required = false, defaultValue = "0") int modulePage,
			@RequestParam(value = "programmePage", required = false, defaultValue = "0") int programmePage,
			ModelMap model) {
		String studentId = requireStudent(principal);
		PagedResult<Postponement> moduleApplicationPage = postponementService
				.listModuleApplicationsByStudent(studentId, modulePage);
		PagedResult<ProgrammeApplication> programmeApplicationPage = postponementService
				.listProgrammeApplicationsByStudent(studentId, programmePage);
		model.addAttribute("moduleApplicationPage", moduleApplicationPage);
		model.addAttribute("moduleApplications", moduleApplicationPage.getContent());
		model.addAttribute("offeringByCrn", academicService.offeringsByCrn(
				moduleApplicationPage.getContent().stream().map(Postponement::getCrn).toList()));
		model.addAttribute("programmeApplicationPage", programmeApplicationPage);
		model.addAttribute("programmeApplications", programmeApplicationPage.getContent());
		return "studentApplications";
	}

	@RequestMapping(value = "/applications/id/{id}", method = RequestMethod.GET)
	public String moduleApplication(@PathVariable int id, Principal principal, ModelMap model) {
		String studentId = requireStudent(principal);
		Postponement postponement = postponementService.getPostponementForViewer(id);
		if (!studentId.equals(postponement.getStudentId()) || postponement.getGroupId() != null) {
			throw new AccessDeniedException("You may only view your own applications.");
		}
		model.addAttribute("postponement", postponement);
		model.addAttribute("academicContext", academicService.offeringForPostponement(id).orElse(null));
		return "studentApplicationDetail";
	}

	@RequestMapping(value = "/applications/group/{groupId}", method = RequestMethod.GET)
	public String programmeApplication(@PathVariable int groupId, Principal principal, ModelMap model) {
		requireStudent(principal);
		ProgrammeApplication application = postponementService.getProgrammeApplicationForViewer(groupId);
		model.addAttribute("application", application);
		model.addAttribute("offeringByCrn", academicService.offeringsByCrn(
				application.getModules().stream().map(Postponement::getCrn).toList()));
		model.addAttribute("studentView", Boolean.TRUE);
		return "programmeApplicationDetail";
	}

	@RequestMapping(value = "/applications/withdraw/id/{id}", method = RequestMethod.POST)
	public String withdraw(@PathVariable int id, Principal principal, RedirectAttributes redirectAttributes) {
		requireStudent(principal);
		try {
			postponementService.withdrawPostponement(id);
			redirectAttributes.addFlashAttribute("message", "Your application has been withdrawn.");
		} catch (InvalidPostponementStateException e) {
			redirectAttributes.addFlashAttribute("message", e.getMessage());
		}
		return "redirect:/student/applications";
	}

	@RequestMapping(value = "/applications/withdraw/group/{groupId}", method = RequestMethod.POST)
	public String withdrawProgramme(@PathVariable int groupId, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireStudent(principal);
		try {
			postponementService.withdrawProgrammeApplication(groupId);
			redirectAttributes.addFlashAttribute("message",
					"The pending modules of your programme application have been withdrawn.");
		} catch (InvalidPostponementStateException e) {
			redirectAttributes.addFlashAttribute("message", e.getMessage());
		}
		return "redirect:/student/applications";
	}

	@RequestMapping(value = "/profile", method = RequestMethod.GET)
	public String profile(Principal principal, ModelMap model) {
		String studentId = requireStudent(principal);
		populateProfile(studentId, model);
		return "studentProfile";
	}

	/** Students may change only their contact email. */
	@RequestMapping(value = "/profile", method = RequestMethod.POST)
	public String updateProfile(@RequestParam("email") String email, Principal principal, ModelMap model) {
		String studentId = requireStudent(principal);
		String trimmed = email == null ? "" : email.trim();
		if (trimmed.length() > 30 || !EMAIL.matcher(trimmed).matches()) {
			model.addAttribute("message", "Enter a valid email address of up to 30 characters.");
		} else {
			try {
				studentService.updateStudentEmail(studentId, trimmed);
				model.addAttribute("message", "Your email address has been updated.");
			} catch (DataAccessException e) {
				logger.error("Student profile update failed", e);
				model.addAttribute("message", "Your email address could not be updated.");
			}
		}
		populateProfile(studentId, model);
		return "studentProfile";
	}

	private void populateProfile(String studentId, ModelMap model) {
		Student student = studentService.getStudent(studentId);
		model.addAttribute("student", student);
		try {
			model.addAttribute("programmeId", programmeService.getStudentProgrammeId(studentId));
		} catch (DataAccessException e) {
			model.addAttribute("programmeId", null);
		}
		List<Module> modules = moduleService.listStudentModules(studentId);
		model.addAttribute("registeredModules", modules);
	}

	private String requireStudent(Principal principal) {
		if (principal == null || principal.getName() == null) {
			throw new AccessDeniedException("An authenticated student account is required.");
		}
		return principal.getName();
	}
}
