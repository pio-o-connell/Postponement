package com.postponementsystem.controllers;

import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.Module;
import com.postponementsystem.domain.Student;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.exceptions.RecordInUseException;
import com.postponementsystem.service.PostponementService;
import com.postponementsystem.service.ModuleService;
import com.postponementsystem.service.ProgrammeService;
import com.postponementsystem.service.StudentService;




@Controller
@RequestMapping("/admin/student")
public class StudentController {

		
		@Autowired
		StudentService studentService;
		
		@Autowired
		ProgrammeService programmeService;
		
		@Autowired
		ModuleService moduleService;
		
		@Autowired
		PostponementService postponementService;
		
		
		@RequestMapping(value="/listall", method = RequestMethod.GET) 
		public String listAll(@RequestParam(value = "archived", required = false, defaultValue = "false") boolean archived,
				@RequestParam(value = "page", required = false, defaultValue = "0") int page,
				@RequestParam(value = "size", required = false, defaultValue = "10") int size, ModelMap model) {
			addStudentPage(model, archived, page, size);
			model.addAttribute("message", archived ? "List of archived students" : "List of Students");
			return "displayStudents";
		}

		private void addStudentPage(ModelMap model, boolean archived, int page, int size) {
			PagedResult<Student> studentPage = studentService.listStudents(archived, page, size);
			model.addAttribute("studentPage", studentPage);
			model.addAttribute("students", studentPage.getContent());
			model.addAttribute("showArchived", archived);
		}
		
		
		@RequestMapping(value= "/display/id/{id}", method = RequestMethod.GET)
		public String displayStudentById(@PathVariable String id, ModelMap model){
			//get student by id and get their details
			Student student = studentService.getStudent(id);
			model.addAttribute("message", "Student "+ id);
			model.addAttribute("firstname", student.getFirstName());
			model.addAttribute("lastname", student.getLastName());
			model.addAttribute("email", student.getEmail());
			
			//get the programme the student is registered on
			String programmeID =null;
			try {
				programmeID = programmeService.getStudentProgrammeId(id);
				} catch (Exception e) {
				System.out.println("no programme");
			}
			
			model.addAttribute("programme", programmeID);	
			
			//get the student's registered modules
			ArrayList<String> moduleIDList = new ArrayList<String>();
			try {
				List<Module> moduleList = moduleService.listStudentModules(id);
				for(Module module: moduleList){
					String moduleId = module.getModuleId();
					moduleIDList.add(moduleId);
				}
			} catch (Exception e) {
				System.out.println("No modules");
			}
			model.addAttribute("modules", moduleIDList);
			
			//get the student's postponements
			ArrayList<Postponement> postponementList = new ArrayList<Postponement>();
			try {
				List<Postponement> postponementDBList = postponementService.listPostponementsByStudent(id);
				for(Postponement postponement: postponementDBList){
					postponementList.add(postponement);
				}
			} catch (Exception e) {
				System.out.println("No postponements");
				
			} 
			model.addAttribute("postponements",postponementList);
			
			return "displayStudent";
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
			addStudentPage(model, false, 0, 10);
			return "displayStudents";
		}

		@RequestMapping(value= "/restore/id/{id}", method = RequestMethod.POST)
		public String restoreStudent(@PathVariable String id, ModelMap model){
			studentService.restoreStudent(id);
			model.addAttribute("message", "Student "+ id + " has been restored");
			addStudentPage(model, false, 0, 10);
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
			addStudentPage(model, false, 0, 10);
			return "displayStudents";
		}
		
	
		@RequestMapping(value= "/addNew", method = RequestMethod.GET)
		public String addNewStudent(ModelMap model){
			model.addAttribute("student", new Student());
			return "newStudent";
		}
		
		
		@RequestMapping(value= "/addNew", method = RequestMethod.POST)
		public String displayNewStudent(@ModelAttribute ("student") @Valid Student student, BindingResult result, 
				ModelMap model){
			
			if(result.hasErrors()){
				return "newStudent";
			}	
			
			try {
				model.addAttribute("id", student.getStudentId());
				model.addAttribute("firstname", student.getFirstName());
				model.addAttribute("lastname", student.getLastName());
				model.addAttribute("email", student.getEmail());
				
				studentService.createStudent(student.getStudentId(), student.getFirstName(),student.getLastName(),
						student.getEmail());
				model.addAttribute("message", "Student " + student.getStudentId()+ " has been added");
				addStudentPage(model, false, 0, 10);
			} catch (Exception e) {
				System.out.println("creation of student failed");
				model.addAttribute("message", "Creation of new student failed. ");
				addStudentPage(model, false, 0, 10);
				
			}
			
			
			return "displayStudents";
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
			String id = student.getStudentId();
			model.addAttribute("message", "Student "+ id);
			model.addAttribute("id", id);
			model.addAttribute("firstname", studentService.getStudent(id).getFirstName());
			model.addAttribute("lastname", studentService.getStudent(id).getLastName());
			model.addAttribute("email", studentService.getStudent(id).getEmail());
	
			//get the programme the student is registered on
			String programmeID = null;
			try {
				programmeID = programmeService.getStudentProgrammeId(id);
				} catch (Exception e) {
				System.out.println("no programme");
				
			}
			
			model.addAttribute("programme", programmeID);	
			
			//get the student's registered modules
			ArrayList<String> moduleIDList = new ArrayList<String>();
			try {
				List<Module> moduleList = moduleService.listStudentModules(id);
				for(Module module: moduleList){
					String moduleId = module.getModuleId();
					moduleIDList.add(moduleId);
				}
			} catch (Exception e) {
				System.out.println("No modules");
				
			}
			model.addAttribute("modules", moduleIDList);
			
			//get the student's postponements
			ArrayList<Postponement> postponementList = new ArrayList<Postponement>();
			try {
				List<Postponement> postponementDBList = postponementService.listPostponementsByStudent(id);
				for(Postponement postponement: postponementDBList){
					postponementList.add(postponement);
				}
			} catch (Exception e) {
				System.out.println("No postponements");
				
			} 
			model.addAttribute("postponements",postponementList);
			
			return "displayStudent";
		}
		
	}   
	








