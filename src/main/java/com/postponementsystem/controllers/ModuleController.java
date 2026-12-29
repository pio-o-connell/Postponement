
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
import com.postponementsystem.dto.OfferingView;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.exceptions.RecordInUseException;
import com.postponementsystem.service.AcademicStructureService;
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
	@Autowired
	AcademicStructureService academicService;
	
	@RequestMapping(value="/listall",method=RequestMethod.GET)
	public String listAll(@RequestParam(value = "archived", required = false, defaultValue = "false") boolean archived,
			@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			ModelMap model){
		addModulePage(model, archived, page);
		return "displayModules";
	}

	private void addModulePage(ModelMap model, boolean archived, int page) {
		PagedResult<OfferingView> modulePage = academicService.offeringPage(archived, page);
		model.addAttribute("modulePage", modulePage);
		model.addAttribute("offerings", modulePage.getContent());
		model.addAttribute("showArchived", archived);
		model.addAttribute("choices", academicService.choices());
		model.addAttribute("lecturers", lecturerService.listLecturers());
	}
	
	
	@RequestMapping(value= "/list/id/{id}", method = RequestMethod.GET)
	public String displayModuleById(@PathVariable String id, ModelMap model){
		model.addAttribute("id", id);
		model.addAttribute("offerings", academicService.offeringsForModuleCode(id));
		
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
		model.addAttribute("studentId", studentId);
		model.addAttribute("offerings", academicService.registeredOfferings(studentId));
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
	
	
	/** Every value is chosen explicitly in the Add dialog; nothing is inferred from a code or name. */
	@RequestMapping(value = "/addModule", method = RequestMethod.POST)
	public String displayNewModule(@RequestParam("programme") String programme, @RequestParam("year") int year,
			@RequestParam("module") String module, @RequestParam("semester") String semester,
			@RequestParam("crnNumber") int crn, @RequestParam("lectId") String lectId, ModelMap model) {
		try {
			String[] parts = semester.split("\\|");
			academicService.createOffering(programme, year, module, parts[0], Integer.parseInt(parts[1]), crn, lectId);
			model.addAttribute("message", "Module " + module + " with CRN " + crn + " has been added to "
					+ programme + " year " + year + " (" + parts[0] + ", semester " + parts[1] + ")");
		} catch (RuntimeException e) {
			model.addAttribute("message", "Creation of the module offering failed: " + e.getMessage());
		}
		addModulePage(model, false, 0);
		return "displayModules";
	}

	@RequestMapping(value= "/delete/crn/{crnNumber}", method = RequestMethod.POST)
	public String deleteModuleByCrn(@PathVariable int crnNumber, ModelMap model)
	{
		try {
			boolean archived = academicService.removeOffering(crnNumber);
			model.addAttribute("message", archived
					? "CRN "+ crnNumber + " has registrations or postponement applications, so it has been archived and its history preserved"
					: "CRN "+ crnNumber + " has been deleted");
		} catch (RuntimeException e) {
			model.addAttribute("message", e.getMessage());
		}
		addModulePage(model, false, 0);
		return "displayModules";
	}

	@RequestMapping(value= "/restore/crn/{crnNumber}", method = RequestMethod.POST)
	public String restoreModule(@PathVariable int crnNumber, ModelMap model)
	{
		academicService.restoreOffering(crnNumber);
		model.addAttribute("message", "CRN "+ crnNumber + " has been restored. Check its lecturer on the Assignments screen");
		addModulePage(model, false, 0);
		return "displayModules";
	}

	/** Updates the lecturer and the academic year/semester of one offering. */
	@RequestMapping(value = "/update", method = RequestMethod.POST)
	public String updateModule(@RequestParam("crnNumber") int crnNumber,
			@RequestParam(value = "lectId", required = false) String lectId,
			@RequestParam("semester") String semester, ModelMap model) {
		try {
			String[] parts = semester.split("\\|");
			academicService.updateOffering(crnNumber, lectId, parts[0], Integer.parseInt(parts[1]));
			model.addAttribute("message", "CRN " + crnNumber + " has been modified");
		} catch (RuntimeException e) {
			model.addAttribute("message", "Modification of CRN " + crnNumber + " failed: " + e.getMessage());
		}
		addModulePage(model, false, 0);
		return "displayModules";
	}

	private void addSelectionLists(ModelMap model) {
		model.addAttribute("lecturers", lecturerService.listLecturers());
		model.addAttribute("semesters", semesterService.listSemesters());
	}
	
	

	
	
	@RequestMapping(value= "/advancedlist", method = RequestMethod.GET)
	public String moduleSearchById(ModelMap model){
		model.addAttribute("moduleOptions", academicService.choices().modules().stream()
				.collect(java.util.stream.Collectors.toMap(m -> m.code(), m -> m.name(), (a, b) -> a,
						java.util.TreeMap::new)));
		model.addAttribute("module", new Module());
		return "moduleSearch";
	}
	
	
	@RequestMapping(value="/moduleSearchResult",method=RequestMethod.POST)
	public String displayModuleSeachById(@ModelAttribute("module")Module module, ModelMap model){
		String id = module.getModuleId();
		model.addAttribute("message", "Module "+ id);
		model.addAttribute("id", id);
		model.addAttribute("offerings", academicService.offeringsForModuleCode(id));
		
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
	
	

