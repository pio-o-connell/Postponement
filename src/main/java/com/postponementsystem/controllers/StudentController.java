package com.postponementsystem.controllers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.postponementsystem.domain.Student;
import com.postponementsystem.dto.AcademicChoices;
import com.postponementsystem.dto.EnrolmentView;
import com.postponementsystem.dto.OfferingView;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.exceptions.RecordInUseException;
import com.postponementsystem.service.AcademicStructureService;
import com.postponementsystem.service.PostponementService;
import com.postponementsystem.service.ModuleService;
import com.postponementsystem.service.StudentService;




@Controller
@RequestMapping("/admin/student")
public class StudentController {

		private static final Logger logger = LoggerFactory.getLogger(StudentController.class);
		
		@Autowired
		StudentService studentService;
		
		@Autowired
		AcademicStructureService academicService;
		
		@Autowired
		ModuleService moduleService;
		
		@Autowired
		PostponementService postponementService;
		
		
		@RequestMapping(value="/listall", method = RequestMethod.GET) 
		public String listAll(@RequestParam(value = "archived", required = false, defaultValue = "false") boolean archived,
				@RequestParam(value = "page", required = false, defaultValue = "0") int page,
				ModelMap model) {
			addStudentPage(model, archived, page);
			return "displayStudents";
		}

		private void addStudentPage(ModelMap model, boolean archived, int page) {
			PagedResult<Student> studentPage = studentService.listStudents(archived, page);
			Map<String, List<EnrolmentView>> studentEnrolments = new LinkedHashMap<>();
			List<String> studentIds = studentPage.getContent().stream().map(Student::getStudentId).toList();
			for (EnrolmentView enrolment : academicService.enrolmentsFor(studentIds)) {
				studentEnrolments.computeIfAbsent(enrolment.studentId(), key -> new ArrayList<>()).add(enrolment);
			}
			model.addAttribute("studentPage", studentPage);
			model.addAttribute("students", studentPage.getContent());
			model.addAttribute("studentEnrolments", studentEnrolments);
			model.addAttribute("showArchived", archived);
			model.addAttribute("programmeYearOptions", programmeYearOptions());
		}

		/** Every programme and year a student can be placed in, labelled with the visible name and code. */
		private Map<String, String> programmeYearOptions() {
			Map<String, String> options = new LinkedHashMap<>();
			for (AcademicChoices.ProgrammeOption programme : academicService.choices().programmes()) {
				for (int year = 1; year <= programme.numYears(); year++) {
					options.put(programme.code() + "|" + year,
							programme.name() + " (" + programme.code() + ") - Year " + year);
				}
			}
			return options;
		}

		private static String[] splitProgrammeYear(String value) {
			String[] parts = value == null ? new String[0] : value.split("\\|");
			if (parts.length != 2) {
				throw new IllegalArgumentException("Select a programme and year.");
			}
			try {
				Integer.parseInt(parts[1]);
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("Select a programme and year.", e);
			}
			return parts;
		}

		private StudentView loadStudent(String id) {
			try {
				return new StudentView(studentService.getStudent(id), academicService.registeredOfferings(id),
						academicService.enrolmentsFor(List.of(id)));
			} catch (EmptyResultDataAccessException e) {
				throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The selected student does not exist.", e);
			}
		}

		private record StudentView(Student student, List<OfferingView> offerings, List<EnrolmentView> enrolments) {
			Set<Integer> crns() {
				Set<Integer> crns = new LinkedHashSet<>();
				offerings.forEach(offering -> crns.add(offering.crn()));
				return crns;
			}

			String currentProgrammeYear() {
				return enrolments.size() == 1
						? enrolments.get(0).programmeCode() + "|" + enrolments.get(0).yearNumber() : null;
			}
		}
		
		
		@RequestMapping(value= "/display/id/{id}", method = RequestMethod.GET)
		public String displayStudentById(@PathVariable String id,
				@RequestParam(value = "editRegistrations", defaultValue = "false") boolean editing,
				@RequestParam(value = "programmeId", required = false) String selectedProgramme, ModelMap model){
			StudentView view = loadStudent(id);
			Student student = view.student();
			model.addAttribute("id", student.getStudentId());
			model.addAttribute("firstname", student.getFirstName());
			model.addAttribute("lastname", student.getLastName());
			model.addAttribute("email", student.getEmail());
			model.addAttribute("enrolments", view.enrolments());
			model.addAttribute("offerings", view.offerings());
			model.addAttribute("postponements", postponementService.listPostponementsByStudent(id));
			model.addAttribute("editingRegistrations", editing);
			model.addAttribute("hasRegistrations", !view.offerings().isEmpty());
			if (editing) {
				populateRegistrationEditor(view, selectedProgramme, model);
			}
			return "displayStudent";
		}

		@RequestMapping(value = "/display/id/{id}/registrations/edit", method = RequestMethod.GET)
		public String editRegistrationFragment(@PathVariable String id,
				@RequestParam(value = "programmeId", required = false) String selectedProgramme, ModelMap model) {
			StudentView view = loadStudent(id);
			model.addAttribute("id", view.student().getStudentId());
			model.addAttribute("hasRegistrations", !view.offerings().isEmpty());
			model.addAttribute("registrationDialog", true);
			populateRegistrationEditor(view, selectedProgramme, model);
			return "studentRegistrationEditor";
		}

		@RequestMapping(value = "/display/id/{id}/registrations/view", method = RequestMethod.GET)
		public String viewRegistrations(@PathVariable String id, ModelMap model) {
			StudentView view = loadStudent(id);
			model.addAttribute("enrolments", view.enrolments());
			model.addAttribute("offerings", view.offerings());
			return "studentRegistrationView";
		}

		@RequestMapping(value = "/registration-options", method = RequestMethod.GET)
		public String registrationOptions(@RequestParam("programmeId") String programmeId, ModelMap model) {
			String[] parts;
			try {
				parts = splitProgrammeYear(programmeId);
			} catch (IllegalArgumentException e) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
			}
			Map<String, String> options = programmeYearOptions();
			if (!options.containsKey(programmeId)) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an available programme and year.");
			}
			model.addAttribute("selectedProgramme", programmeId);
			model.addAttribute("selectedProgrammeLabel", options.get(programmeId));
			model.addAttribute("availableOfferings",
					academicService.offeringsForProgrammeYear(parts[0], Integer.parseInt(parts[1])));
			model.addAttribute("selectedCrns", List.of());
			return "studentRegistrationOptions";
		}

		private void populateRegistrationEditor(StudentView view, String selectedProgramme, ModelMap model) {
			Map<String, String> options = programmeYearOptions();
			model.addAttribute("programmeYearOptions", options);
			if (selectedProgramme == null) {
				selectedProgramme = view.currentProgrammeYear();
			}
			if (selectedProgramme != null && options.containsKey(selectedProgramme)) {
				String[] parts = splitProgrammeYear(selectedProgramme);
				model.addAttribute("selectedProgramme", selectedProgramme);
				model.addAttribute("selectedProgrammeLabel", options.get(selectedProgramme));
				model.addAttribute("availableOfferings",
						academicService.offeringsForProgrammeYear(parts[0], Integer.parseInt(parts[1])));
			}
			if (!model.containsAttribute("selectedCrns")) {
				model.addAttribute("selectedCrns", view.crns());
			}
		}

		@RequestMapping(value = "/display/id/{id}/registrations", method = RequestMethod.POST)
		public String updateRegistrations(@PathVariable String id,
				@RequestParam(value = "programmeId", required = false) String programmeId,
				@RequestParam(value = "crns", required = false) List<String> crnValues,
				@RequestParam(value = "confirmed", defaultValue = "false") boolean confirmed,
				RedirectAttributes redirectAttributes) {
			List<Integer> crns = new ArrayList<>();
			try {
				if (crnValues != null) {
					for (String crn : crnValues) {
						try {
							crns.add(Integer.valueOf(crn));
						} catch (NumberFormatException e) {
							throw new IllegalArgumentException("Select valid module offerings.", e);
						}
					}
				}
				String[] parts = splitProgrammeYear(programmeId);
				int year = Integer.parseInt(parts[1]);
				academicService.requireOfferingsIn(parts[0], year, crns);
				moduleService.replaceStudentRegistrations(id, AcademicStructureService.legacyProgrammeId(parts[0], year),
						crns, confirmed);
				academicService.setEnrolmentYear(id, parts[0], year);
				redirectAttributes.addFlashAttribute("message", "Student programme and module registrations have been updated.");
			} catch (IllegalArgumentException e) {
				try {
					studentService.getStudent(id);
				} catch (EmptyResultDataAccessException missingStudent) {
					redirectAttributes.addFlashAttribute("message", "The selected student does not exist.");
					redirectAttributes.addFlashAttribute("flashType", "error");
					return "redirect:/admin/student/listall";
				}
				redirectAttributes.addFlashAttribute("message", e.getMessage());
				redirectAttributes.addFlashAttribute("flashType", "error");
				preserveRegistrationForm(redirectAttributes, programmeId, crns);
			} catch (DataAccessException e) {
				logger.error("Could not update registrations for student {}", id, e);
				redirectAttributes.addFlashAttribute("message", "The registrations could not be updated. Please try again.");
				redirectAttributes.addFlashAttribute("flashType", "error");
				preserveRegistrationForm(redirectAttributes, programmeId, crns);
			}
			redirectAttributes.addAttribute("id", id);
			return "redirect:/admin/student/display/id/{id}";
		}

		private void preserveRegistrationForm(RedirectAttributes attributes, String programmeId, List<Integer> crns) {
			attributes.addFlashAttribute("selectedCrns", crns == null ? List.of() : crns);
			attributes.addAttribute("editRegistrations", true);
			if (programmeId != null && !programmeId.isBlank()) {
				attributes.addAttribute("programmeId", programmeId);
			}
		}
		
		
		@RequestMapping(value= "/delete/id/{id}", method = RequestMethod.POST)
		public String deleteStudentById(@PathVariable String id, ModelMap model){
			try {
				boolean archived = studentService.removeStudent(id);
				model.addAttribute("message", archived
						? "Student "+ id + " has postponement applications, so the record has been archived and its history preserved"
						: "Student "+ id + " has been deleted");
			} catch (RecordInUseException e) {
				model.addAttribute("message", e.getMessage());
			}
			addStudentPage(model, false, 0);
			return "displayStudents";
		}

		@RequestMapping(value= "/restore/id/{id}", method = RequestMethod.POST)
		public String restoreStudent(@PathVariable String id, ModelMap model){
			studentService.restoreStudent(id);
			model.addAttribute("message", "Student "+ id + " has been restored");
			addStudentPage(model, false, 0);
			return "displayStudents";
		}

		/** Full update of the editable student details, used by the Edit popup. */
		@RequestMapping(value= "/update", method = RequestMethod.POST)
		public String updateStudent(@RequestParam("studentId") String studentId,
				@RequestParam("firstName") String firstName, @RequestParam("lastName") String lastName,
				@RequestParam("email") String email, ModelMap model){
			if (firstName.trim().isEmpty() || lastName.trim().isEmpty() || firstName.length() > 20
					|| lastName.length() > 30 || email.length() > 30) {
				model.addAttribute("message", "Modification of student "+ studentId+ " failed: check the names (up to 20 and 30 characters) and email (up to 30).");
			} else {
				try {
					studentService.updateStudent(studentId, firstName.trim(), lastName.trim(), email.trim());
					model.addAttribute("message", "Student "+ studentId+ " has been modified");
				} catch (Exception e) {
					model.addAttribute("message", "Modification of student "+ studentId+ " failed");
				}
			}
			addStudentPage(model, false, 0);
			return "displayStudents";
		}
		
	
		@RequestMapping(value= "/addNew", method = RequestMethod.GET)
		public String addNewStudent(ModelMap model){
			model.addAttribute("student", new Student());
			populateNewStudentRegistrations(model, null, List.of());
			return "newStudent";
		}
		
		
		@RequestMapping(value= "/addNew", method = RequestMethod.POST)
		public String displayNewStudent(@ModelAttribute ("student") @Valid Student student, BindingResult result,
				@RequestParam(value = "programmeId", required = false) String programmeId,
				@RequestParam(value = "crns", required = false) List<String> crnValues,
				ModelMap model){
			List<String> selectedCrns = crnValues == null ? List.of() : crnValues;
			if (result.hasErrors()) {
				populateNewStudentRegistrations(model, programmeId, selectedCrns);
				return "newStudent";
			}
			try {
				if ((programmeId == null || programmeId.isBlank()) && selectedCrns.isEmpty()) {
					studentService.createStudent(student.getStudentId(), student.getFirstName(),
							student.getLastName(), student.getEmail());
				} else {
					List<Integer> crns = new ArrayList<>();
					for (String crn : selectedCrns) {
						try {
							crns.add(Integer.valueOf(crn));
						} catch (NumberFormatException e) {
							throw new IllegalArgumentException("Select valid module offerings.", e);
						}
					}
					String[] parts = splitProgrammeYear(programmeId);
					int year = Integer.parseInt(parts[1]);
					academicService.requireOfferingsIn(parts[0], year, crns);
					studentService.createStudentWithRegistrations(student.getStudentId(), student.getFirstName(),
							student.getLastName(), student.getEmail(),
							AcademicStructureService.legacyProgrammeId(parts[0], year), crns);
				}
				model.addAttribute("message", "Student " + student.getStudentId()+ " has been added");
				addStudentPage(model, false, 0);
				return "displayStudents";
			} catch (IllegalArgumentException e) {
				model.addAttribute("message", e.getMessage());
			} catch (DataAccessException e) {
				logger.error("Could not create student {}", student.getStudentId(), e);
				model.addAttribute("message", "Creation of new student failed. Please check the details and try again.");
			}
			model.addAttribute("flashType", "error");
			populateNewStudentRegistrations(model, programmeId, selectedCrns);
			return "newStudent";
		}

		private void populateNewStudentRegistrations(ModelMap model, String programmeId, List<String> selectedCrns) {
			Map<String, String> options = programmeYearOptions();
			model.addAttribute("programmeYearOptions", options);
			Set<Integer> crns = new LinkedHashSet<>();
			for (String crn : selectedCrns) {
				try {
					crns.add(Integer.valueOf(crn));
				} catch (NumberFormatException e) {
					// an invalid value simply stays unselected; the POST handler reports it
				}
			}
			model.addAttribute("selectedCrns", crns);
			if (programmeId != null && options.containsKey(programmeId)) {
				String[] parts = splitProgrammeYear(programmeId);
				model.addAttribute("selectedProgramme", programmeId);
				model.addAttribute("selectedProgrammeLabel", options.get(programmeId));
				model.addAttribute("availableOfferings",
						academicService.offeringsForProgrammeYear(parts[0], Integer.parseInt(parts[1])));
			}
		}
		
		@RequestMapping(value= "/advancedlist", method = RequestMethod.GET)
		public String studentSearchById(ModelMap model){
			List<Student> studentIdList = studentService.listStudents();
			model.addAttribute("studentIdList", studentIdList);
			model.addAttribute("student", new Student());
			return "studentSearch";
		}
		
		
		@RequestMapping(value="/studentSearchResult",method=RequestMethod.POST)
		public String displayStudentSeachById(@ModelAttribute("student")Student student, ModelMap model){
			return displayStudentById(student.getStudentId(), false, null, model);
		}
		
	}   
	








