
package com.postponementsystem.controllers;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import jakarta.servlet.ServletContext;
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
import com.postponementsystem.domain.Module;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.exceptions.RecordInUseException;
import com.postponementsystem.service.PostponementService;
import com.postponementsystem.service.LecturerService;
import com.postponementsystem.service.ModuleService;
import com.postponementsystem.service.SemesterService;


@Controller
@RequestMapping("/admin/module")
public class ModuleController {
	@Autowired
	ModuleService moduleService;
	@Autowired
	PostponementService postponementService;
	@Autowired
	LecturerService lecturerService;
	@Autowired
	SemesterService semesterService;
	@Autowired
	private ServletContext servletContext;
	
	@RequestMapping(value="/listall",method=RequestMethod.GET)
	public String listAll(@RequestParam(value = "archived", required = false, defaultValue = "false") boolean archived,
			@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			@RequestParam(value = "size", required = false, defaultValue = "10") int size, ModelMap model){
		addModulePage(model, archived, page, size);
		model.addAttribute("message", "List of modules");
		return "displayModules";
	}

	private void addModulePage(ModelMap model, boolean archived, int page, int size) {
		PagedResult<Module> modulePage = moduleService.listModules(archived, page, size);
		model.addAttribute("modulePage", modulePage);
		model.addAttribute("modules", modulePage.getContent());
		model.addAttribute("showArchived", archived);
		model.addAttribute("now", new java.util.Date());
		addSelectionLists(model);
	}
	
	
	@RequestMapping(value= "/list/id/{id}", method = RequestMethod.GET)
	public String displayModuleById(@PathVariable String id, ModelMap model){
		List<Module> listModules = moduleService.listModulesById(id);
		model.addAttribute("id", id);
		model.addAttribute("modules",listModules);
		
		ArrayList<Postponement> postponementList = new ArrayList<Postponement>();
		try {
			List<Postponement> postponementDBList = postponementService.listPostponementsByModule(id);
			for(Postponement postponement: postponementDBList){
				postponementList.add(postponement);
			}
		} catch (Exception e) {
			System.out.println("No postponements");
			
		} 
		model.addAttribute("postponements",postponementList);
		return "displayModulesId";
	}
	
	
	
	@RequestMapping(value = "/advancedlist/studentId/{studentId}", method = RequestMethod.GET)
	public String listModulesByStudent(@PathVariable String studentId,
			ModelMap model) {
		Date date = new java.util.Date();
		List<Module> listModules = moduleService.listStudentModules(studentId);
		model.addAttribute("modules", listModules);
		model.addAttribute("now", date);
		addSelectionLists(model);
		return "displayModulesByStudentId";

	}
	
	
	

	@RequestMapping(value= "/addNew", method = RequestMethod.GET)
	public String addNewModule(ModelMap model){
		List<Lecturer> listLecturers = lecturerService.listLecturers();
		model.addAttribute("coordinatorList",listLecturers );
		
		model.addAttribute("semesterList", semesterService.listSemesters());
		model.addAttribute("newModule", new Module());
		return "newMAdd1";
	}
	
	
	@RequestMapping(value = "/addModule", method = RequestMethod.POST)
	public String displayNewModule(@ModelAttribute("newModule") @Valid Module newModule, BindingResult result,ModelMap model) {
		if (result.hasErrors()) {
			return "newMAdd1";
		}
		
		model.addAttribute("moduleId",newModule.getModuleId());
		model.addAttribute("crnNumber",newModule.getCrnNumber());
		model.addAttribute("name",newModule.getName());
		model.addAttribute("lectId",newModule.getLectId());
		model.addAttribute("semesterId",newModule.getSemesterId());
		try {
			moduleService.createModule(newModule.getModuleId(), newModule.getCrnNumber(), newModule.getName(),
					newModule.getLectId() == null || newModule.getLectId().isEmpty() ? null : newModule.getLectId(),
					newModule.getSemesterId());
			model.addAttribute("message", "Module "+ newModule.getModuleId() + " with CRN "+ newModule.getCrnNumber()+
					" has been added");
			addModulePage(model, false, 0, 10);
		} catch (Exception e) {
			model.addAttribute("message", "Creation of new module failed. ");
			addModulePage(model, false, 0, 10);
			
		}
		return "displayModules";
	} 
	
	
	
	
	@RequestMapping(value= "/delete/id/{moduleId}/crn/{crnNumber}", method = RequestMethod.POST)
	public String deleteModuleByIdByCRN(@PathVariable String moduleId ,@PathVariable int crnNumber, ModelMap model)
	{
		try {
			boolean archived = moduleService.removeModule(moduleId, crnNumber);
			model.addAttribute("message", archived
					? "Module "+ moduleId + " has postponement applications, so it has been archived and its history preserved"
					: "Module "+ moduleId + " with CRN "+ crnNumber+ " has been deleted");
		} catch (RecordInUseException e) {
			model.addAttribute("message", e.getMessage());
		}
		addModulePage(model, false, 0, 10);
		return "displayModules";
		
		}

	@RequestMapping(value= "/restore/id/{moduleId}/crn/{crnNumber}", method = RequestMethod.POST)
	public String restoreModule(@PathVariable String moduleId ,@PathVariable int crnNumber, ModelMap model)
	{
		moduleService.restoreModule(moduleId, crnNumber);
		model.addAttribute("message", "Module "+ moduleId + " has been restored. Check its lecturer on the Assignments screen");
		addModulePage(model, false, 0, 10);
		return "displayModules";
	}

	/** Full update of a module's editable details (name, lecturer, semester), used by the Edit popup. */
	@RequestMapping(value = "/update", method = RequestMethod.POST)
	public String updateModule(@RequestParam("moduleId") String moduleId, @RequestParam("crnNumber") int crnNumber,
			@RequestParam("name") String name,
			@RequestParam(value = "lectId", required = false) String lectId,
			@RequestParam("semesterId") String semesterId, ModelMap model) {
		String trimmed = name.trim();
		if (trimmed.length() < 2 || trimmed.length() > 45) {
			model.addAttribute("message", "Modification of module " + moduleId
					+ " failed: the name must be 2 to 45 characters.");
		} else {
			try {
				moduleService.updateModule(moduleId, crnNumber, trimmed,
						lectId == null || lectId.isEmpty() ? null : lectId, semesterId);
				model.addAttribute("message", "Module " + moduleId + " has been modified");
			} catch (Exception e) {
				model.addAttribute("message", "Modification of module " + moduleId + " has failed");
			}
		}
		addModulePage(model, false, 0, 10);
		return "displayModules";
	}

	private void addSelectionLists(ModelMap model) {
		model.addAttribute("lecturers", lecturerService.listLecturers());
		model.addAttribute("semesters", semesterService.listSemesters());
	}
	
	

	
	
	@RequestMapping(value= "/advancedlist", method = RequestMethod.GET)
	public String moduleSearchById(ModelMap model){
		List<Module> moduleIdList = moduleService.listModules();
		model.addAttribute("moduleIdList", moduleIdList);
		model.addAttribute("module", new Module());
		return "moduleSearch";
	}
	
	
	@RequestMapping(value="/moduleSearchResult",method=RequestMethod.POST)
	public String displayModuleSeachById(@ModelAttribute("module")Module module, ModelMap model){
		String id = module.getModuleId();
		model.addAttribute("message", "Module "+ id);
		List<Module> listModules = moduleService.listModulesById(id);
		model.addAttribute("id", id);
		model.addAttribute("modules",listModules);
		
		ArrayList<Postponement> postponementList = new ArrayList<Postponement>();
		try {
			List<Postponement> postponementDBList = postponementService.listPostponementsByModule(id);
			for(Postponement postponement: postponementDBList){
				postponementList.add(postponement);
			}
		} catch (Exception e) {
			System.out.println("No postponements");
			
		} 
		model.addAttribute("postponements",postponementList);
		return "displayModulesId";
		
	}
}	
	
	

