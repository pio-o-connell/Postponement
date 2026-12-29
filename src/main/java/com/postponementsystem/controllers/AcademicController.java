package com.postponementsystem.controllers;

import java.security.Principal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.service.AcademicStructureService;
import com.postponementsystem.service.LecturerService;
import com.postponementsystem.service.StudentService;

/**
 * Screens for the normalised academic model. Every screen shows the programme, year, module, CRN, academic
 * year, semester and lecturer; creating an offering is a two-step review so the administrator sees exactly
 * what the system is about to do before it is saved.
 */
@Controller
public class AcademicController {

	@Autowired
	AcademicStructureService academicService;
	@Autowired
	LecturerService lecturerService;
	@Autowired
	StudentService studentService;

	@RequestMapping(value = "/admin/academic", method = RequestMethod.GET)
	public String offerings(@RequestParam(value = "programme", required = false) String programme, ModelMap model) {
		addAdminData(model, programme);
		return "academicOfferings";
	}

	/** Step 1: echo the chosen values (including the resolved lecturer name) for confirmation. */
	@RequestMapping(value = "/admin/academic/offering/review", method = RequestMethod.GET)
	public String review(@RequestParam("programme") String programme, @RequestParam("year") int year,
			@RequestParam("module") String module, @RequestParam("semester") String semester,
			@RequestParam("crn") int crn, @RequestParam("lecturer") String lecturer, ModelMap model) {
		addAdminData(model, programme);
		model.addAttribute("review", new Review(programme, year, module, semester, crn, lecturer,
				lecturerName(lecturer)));
		return "academicOfferings";
	}

	/** Step 2: create the offering the administrator has just reviewed. */
	@RequestMapping(value = "/admin/academic/offering", method = RequestMethod.POST)
	public String create(@RequestParam("programme") String programme, @RequestParam("year") int year,
			@RequestParam("module") String module, @RequestParam("semester") String semester,
			@RequestParam("crn") int crn, @RequestParam("lecturer") String lecturer,
			RedirectAttributes redirectAttributes) {
		try {
			String[] parts = semester.split("\\|");
			if (parts.length != 2) {
				throw new IllegalArgumentException("Choose an academic year and semester");
			}
			academicService.createOffering(programme, year, module, parts[0], Integer.parseInt(parts[1]), crn,
					lecturer);
			redirectAttributes.addFlashAttribute("message", "Offering saved: " + module + " (CRN " + crn
					+ ") in " + programme + " year " + year + ", " + parts[0] + " semester " + parts[1] + ".");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("message", e.getMessage());
			redirectAttributes.addFlashAttribute("flashType", "error");
		}
		return "redirect:" + UriComponentsBuilder.fromPath("/admin/academic").queryParam("programme", "{p}")
				.buildAndExpand(programme).encode().toUriString();
	}

	@RequestMapping(value = "/admin/academic/setup", method = RequestMethod.GET)
	public String setup(ModelMap model) {
		model.addAttribute("choices", academicService.choices());
		model.addAttribute("lecturers", lecturerService.listLecturers());
		model.addAttribute("students", studentService.listStudents());
		model.addAttribute("heading", "Academic setup");
		return "academicSetup";
	}

	@RequestMapping(value = "/admin/academic/setup/programme", method = RequestMethod.POST)
	public String addProgramme(@RequestParam("code") String code, @RequestParam("name") String name,
			@RequestParam("years") int years,
			@RequestParam(value = "coordinator", required = false) String coordinator,
			RedirectAttributes ra) {
		return setupAction(ra, "Programme " + code + " saved with " + years + " year(s).", () -> academicService
				.createProgramme(code.trim(), name.trim(), years, coordinator == null || coordinator.isBlank()
						? null : coordinator));
	}

	@RequestMapping(value = "/admin/academic/setup/module", method = RequestMethod.POST)
	public String addModule(@RequestParam("programme") String programme, @RequestParam("code") String code,
			@RequestParam("name") String name, RedirectAttributes ra) {
		return setupAction(ra, "Module " + code + " added to programme " + programme + ".",
				() -> academicService.addModuleToProgramme(programme, code.trim(), name.trim()));
	}

	@RequestMapping(value = "/admin/academic/setup/year", method = RequestMethod.POST)
	public String addYear(@RequestParam("name") String name,
			@RequestParam("start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
			@RequestParam("end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
			RedirectAttributes ra) {
		return setupAction(ra, "Academic year " + name + " saved.",
				() -> academicService.createAcademicYear(name.trim(), start, end));
	}

	@RequestMapping(value = "/admin/academic/setup/semester", method = RequestMethod.POST)
	public String addSemester(@RequestParam("year") String year, @RequestParam("number") int number,
			@RequestParam("start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
			@RequestParam("end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
			RedirectAttributes ra) {
		return setupAction(ra, "Semester " + number + " saved for " + year + ".",
				() -> academicService.createSemester(year, number, start, end));
	}

	@RequestMapping(value = "/admin/academic/setup/enrol", method = RequestMethod.POST)
	public String enrol(@RequestParam("student") String student, @RequestParam("programme") String programme,
			@RequestParam("year") int year, RedirectAttributes ra) {
		return setupAction(ra, "Student " + student + " enrolled on " + programme + ", year " + year + ".",
				() -> academicService.enrol(student, programme, year, null));
	}

	@RequestMapping(value = "/admin/academic/setup/register", method = RequestMethod.POST)
	public String register(@RequestParam("student") String student, @RequestParam("programme") String programme,
			@RequestParam("crn") int crn, RedirectAttributes ra) {
		return setupAction(ra, "Student " + student + " registered for CRN " + crn + " in " + programme + ".",
				() -> academicService.register(student, programme, crn));
	}

	private String setupAction(RedirectAttributes ra, String success, Runnable action) {
		try {
			action.run();
			ra.addFlashAttribute("message", success);
		} catch (IllegalArgumentException | IllegalStateException e) {
			ra.addFlashAttribute("message", e.getMessage());
			ra.addFlashAttribute("flashType", "error");
		}
		return "redirect:/admin/academic/setup";
	}

	@RequestMapping(value = "/admin/academic/assignments", method = RequestMethod.GET)
	public String assignments(@RequestParam(value = "programme", required = false) String programme,
			ModelMap model) {
		model.addAttribute("choices", academicService.choices());
		model.addAttribute("lecturers", lecturerService.listLecturers());
		model.addAttribute("selectedProgramme", programme == null ? "" : programme);
		java.util.List<com.postponementsystem.dto.OfferingView> offerings = programme == null || programme.isBlank()
				? java.util.List.of() : academicService.assignmentsForProgramme(programme);
		model.addAttribute("offerings", offerings);
		model.addAttribute("unassignedCount", offerings.stream().filter(o -> o.lecturerId() == null).count());
		model.addAttribute("programmeRow", programme == null || programme.isBlank() ? null
				: academicService.programme(programme).orElse(null));
		return "academicAssignments";
	}

	/** Changes only the lecturer; module, CRN, year and semester stay exactly as shown on the row. */
	@RequestMapping(value = "/admin/academic/assignments/reassign", method = RequestMethod.POST)
	public String reassign(@RequestParam("programme") String programme, @RequestParam("crn") int crn,
			@RequestParam("academicYear") String academicYear, @RequestParam("semester") int semester,
			@RequestParam("lecturer") String lecturer, RedirectAttributes redirectAttributes) {
		try {
			academicService.updateOffering(crn, lecturer, academicYear, semester);
			redirectAttributes.addFlashAttribute("message", "CRN " + crn + " is now assigned to "
					+ (lecturer.isBlank() ? "no lecturer" : lecturerName(lecturer) + " (" + lecturer + ")") + ".");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("message", e.getMessage());
			redirectAttributes.addFlashAttribute("flashType", "error");
		}
		return "redirect:" + UriComponentsBuilder.fromPath("/admin/academic/assignments")
				.queryParam("programme", "{p}").buildAndExpand(programme).encode().toUriString();
	}

	@RequestMapping(value = "/lecturer/offerings", method = RequestMethod.GET)
	public String lecturerOfferings(Principal principal, ModelMap model) {
		requirePrincipal(principal);
		model.addAttribute("offeringGroups", AcademicStructureService
				.groupBySemester(academicService.offeringsForLecturer(principal.getName())));
		model.addAttribute("heading", "My modules");
		return "lecturerOfferings";
	}

	@RequestMapping(value = "/student/registrations", method = RequestMethod.GET)
	public String studentRegistrations(Principal principal, ModelMap model) {
		requirePrincipal(principal);
		model.addAttribute("offerings", academicService.registeredOfferings(principal.getName()));
		model.addAttribute("heading", "My registered modules");
		return "studentRegistrations";
	}

	private void addAdminData(ModelMap model, String programme) {
		model.addAttribute("choices", academicService.choices());
		model.addAttribute("lecturers", lecturerService.listLecturers());
		model.addAttribute("selectedProgramme", programme == null ? "" : programme);
		model.addAttribute("offerings",
				programme == null || programme.isBlank() ? java.util.List.of()
						: academicService.offeringsForProgramme(programme));
		model.addAttribute("heading", "Module offerings");
	}

	private String lecturerName(String lecturerId) {
		Lecturer lecturer = lecturerService.getLecturer(lecturerId);
		return lecturer.getFirstName() + " " + lecturer.getLastName();
	}

	private static void requirePrincipal(Principal principal) {
		if (principal == null) {
			throw new org.springframework.security.access.AccessDeniedException("Sign in to view this page");
		}
	}

	/** The values awaiting confirmation. */
	public record Review(String programme, int year, String module, String semester, int crn, String lecturer,
			String lecturerName) {
		public String getSemesterLabel() {
			return semester.replace("|", " – Semester ");
		}
	}
}
