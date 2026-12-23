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
import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.exceptions.RecordInUseException;
import com.postponementsystem.service.PostponementService;
import com.postponementsystem.service.LecturerService;
import com.postponementsystem.service.ModuleService;
import com.postponementsystem.service.ProgrammeService;




@Controller
@RequestMapping("/admin/lecturer")
public class LecturerController {

		
		@Autowired
		LecturerService lecturerService;
		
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
			addLecturerPage(model, archived, page, size);
			model.addAttribute("message", archived ? "List of archived lecturers" : "List of Lecturers");
			return "displayLecturers";
		}

		private void addLecturerPage(ModelMap model, boolean archived, int page, int size) {
			PagedResult<Lecturer> lecturerPage = lecturerService.listLecturers(archived, page, size);
			model.addAttribute("lecturerPage", lecturerPage);
			model.addAttribute("lecturers", lecturerPage.getContent());
			model.addAttribute("showArchived", archived);
		}
		
		
		@RequestMapping(value= "/display/id/{id}", method = RequestMethod.GET)
		public String displayLecturerById(@PathVariable String id, ModelMap model){
			//get lecturer by id and get their details
			Lecturer lecturer = lecturerService.getLecturer(id);
			model.addAttribute("message", "Lecturer "+ id);
			model.addAttribute("firstname", lecturer.getFirstName());
			model.addAttribute("lastname", lecturer.getLastName());
			model.addAttribute("email", lecturer.getEmail());
			
			//get the programme the lecturer is registered on
			String programmeID ="No programme";
			try {
	//			programmeID = programmeDAO.getLecturerProgrammeId(id);
				} catch (Exception e) {
				System.out.println("no programme");
				
			}
			
			model.addAttribute("programme", programmeID);	
			
			//get the lecturer's registered modules
			ArrayList<String> moduleIDList = new ArrayList<String>();
			try {
	
			} catch (Exception e) {
				System.out.println("No modules");
				
			}
			model.addAttribute("modules", moduleIDList);
			
			//get the lecturer's postponements
			ArrayList<Postponement> postponementAllList = new ArrayList<Postponement>();
			try {
				List<Postponement> postponementAllDBList = postponementService.listPostponementsByCoordinatorId(id);
				for(Postponement postponement: postponementAllDBList){
					postponementAllList.add(postponement);
				}
			} catch (Exception e) {
				System.out.println("No postponements");
				
			} 
			model.addAttribute("postponements",postponementAllList);
			
			//get the lecturer's unapproved postponements
			ArrayList<Postponement> postponementUnappList = new ArrayList<Postponement>();
			try {
				List<Postponement> postponementUnappDBList = postponementService.listUnapprovedPostponementsByCoordinatorId(id);
				for(Postponement postponement: postponementUnappDBList){
					postponementUnappList.add(postponement);
				}
			} catch (Exception e) {
				System.out.println("No unapproved postponements");
				
			} 
			model.addAttribute("unappPostponements",postponementUnappList);
			
			return "displayLecturer";
		}
		
		
		@RequestMapping(value= "/delete/id/{id}", method = RequestMethod.POST)
		public String deleteLecturerById(@PathVariable String id, ModelMap model){
			try {
				boolean archived = lecturerService.removeLecturer(id);
				model.addAttribute("message", archived
						? "Lecturer "+ id + " is referenced by postponement applications, so the record has been archived and unassigned from all modules and programmes"
						: "Lecturer "+ id + " has been deleted");
			} catch (RecordInUseException e) {
				model.addAttribute("message", e.getMessage());
			}
			
			addLecturerPage(model, false, 0, 10);
			return "displayLecturers";
		}

		@RequestMapping(value= "/restore/id/{id}", method = RequestMethod.POST)
		public String restoreLecturer(@PathVariable String id, ModelMap model){
			lecturerService.restoreLecturer(id);
			model.addAttribute("message", "Lecturer "+ id + " has been restored. Assign them to modules and programmes again on the Assignments screen");
			addLecturerPage(model, false, 0, 10);
			return "displayLecturers";
		}

		/** Full update of the editable lecturer details, used by the Edit popup. */
		@RequestMapping(value= "/update", method = RequestMethod.POST)
		public String updateLecturer(@RequestParam("lectId") String lectId,
				@RequestParam("firstName") String firstName, @RequestParam("lastName") String lastName,
				@RequestParam("email") String email, ModelMap model){
			if (firstName.trim().isEmpty() || lastName.trim().isEmpty() || firstName.length() > 20
					|| lastName.length() > 30 || email.length() > 30) {
				model.addAttribute("message", "Modification of lecturer "+ lectId+ " failed: check the names (up to 20 and 30 characters) and email (up to 30).");
			} else {
				try {
					lecturerService.updateLecturer(lectId, firstName.trim(), lastName.trim(), email.trim());
					model.addAttribute("message", "Lecturer "+ lectId+ " has been modified");
				} catch (Exception e) {
					model.addAttribute("message", "Modification of lecturer "+ lectId+ " has failed");
				}
			}
			addLecturerPage(model, false, 0, 10);
			return "displayLecturers";
		}
		
		@RequestMapping(value= "/addNew", method = RequestMethod.GET)
		public String addNewLecturer(ModelMap model){
			model.addAttribute("lecturer", new Lecturer());
			return "newLecturer";
		}
		
		
		@RequestMapping(value= "/addNew", method = RequestMethod.POST)
		public String displayNewLecturer(@ModelAttribute ("lecturer") @Valid Lecturer lecturer, BindingResult result, 
				ModelMap model){
			
			if(result.hasErrors()){
				return "newLecturer";
			}	
			
			try {
				model.addAttribute("id", lecturer.getLectId());
				model.addAttribute("firstname", lecturer.getFirstName());
				model.addAttribute("lastname", lecturer.getLastName());
				model.addAttribute("email", lecturer.getEmail());
				
				lecturerService.createLecturer(lecturer.getLectId(), lecturer.getFirstName(),lecturer.getLastName(),
						lecturer.getEmail());
				model.addAttribute("message", "Lecturer " + lecturer.getLectId()+ " has been added");
				addLecturerPage(model, false, 0, 10);
			} catch (Exception e) {
				model.addAttribute("message", "Creation of new lecturer failed.");
				addLecturerPage(model, false, 0, 10);
				
			}
			
			
			return "displayLecturers";
		}
		
		/**
		 * This method will produce a dropdown menu to search for a lecturer by id 
		 * 
		 */
		@RequestMapping(value= "/advancedlist", method = RequestMethod.GET)
		public String lecturerSearchById(ModelMap model){
			List<Lecturer> lecturerIdList = lecturerService.listLecturers();
			model.addAttribute("lecturerIdList", lecturerIdList);
			model.addAttribute("lecturer", new Lecturer());
			return "lecturerSearch";
		}
		
		/**
		 * This method will display the lecturer's details when searched for by Id
		 * 
		 */
		@RequestMapping(value="/lecturerSearchResult",method=RequestMethod.POST)
		public String displayLecturerSeachById(@ModelAttribute("lecturer")Lecturer lecturer, ModelMap model){
			String id = lecturer.getLectId();
			model.addAttribute("message", "Lecturer "+ id);
			model.addAttribute("id", id);
			model.addAttribute("firstname",lecturerService.getLecturer(id).getFirstName());
			model.addAttribute("lastname", lecturerService.getLecturer(id).getLastName());
			model.addAttribute("email", lecturerService.getLecturer(id).getEmail());
	
			//get the lecturer's postponements
			ArrayList<Postponement> postponementAllList = new ArrayList<Postponement>();
			try {
				List<Postponement> postponementAllDBList = postponementService.listPostponementsByCoordinatorId(id);
				for(Postponement postponement: postponementAllDBList){
					postponementAllList.add(postponement);
				}
			} catch (Exception e) {
				System.out.println("No postponements");
				
			} 
			model.addAttribute("postponements",postponementAllList);
			
			//get the lecturer's unapproved postponements
			ArrayList<Postponement> postponementUnappList = new ArrayList<Postponement>();
			try {
				List<Postponement> postponementUnappDBList = postponementService.listUnapprovedPostponementsByCoordinatorId(id);
				for(Postponement postponement: postponementUnappDBList){
					postponementUnappList.add(postponement);
				}
			} catch (Exception e) {
				System.out.println("No unapproved postponements");
				
			} 
			model.addAttribute("unappPostponements",postponementUnappList);
			
			return "displayLecturer";
		}
		
		
	}   
	
