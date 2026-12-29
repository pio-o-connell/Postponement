package com.postponementsystem.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.dto.ProgrammeRow;
import com.postponementsystem.service.AcademicStructureService;
import com.postponementsystem.service.LecturerService;


@Controller
@RequestMapping("/admin/programme")
public class ProgrammeController {

	@Autowired
	AcademicStructureService academicService;
	@Autowired
	LecturerService lecturerService;

	@RequestMapping(value="/listall",method=RequestMethod.GET)
	public String listAll(@RequestParam(value = "archived", required = false, defaultValue = "false") boolean archived,
			@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			ModelMap model){
		addProgrammePage(model, archived, page);
		return "displayProgrammes";
	}

	private void addProgrammePage(ModelMap model, boolean archived, int page) {
		PagedResult<ProgrammeRow> programmePage = academicService.programmePage(archived, page);
		model.addAttribute("programmePage", programmePage);
		model.addAttribute("programmes", programmePage.getContent());
		model.addAttribute("showArchived", archived);
		model.addAttribute("lecturers", lecturerService.listLecturers());
	}

	@RequestMapping(value= "/display/id/{id}", method = RequestMethod.GET)
	public String displayProgrammeById(@PathVariable String id, ModelMap model){
		ProgrammeRow programme = academicService.programme(id).orElseThrow(() -> new ResponseStatusException(
				HttpStatus.NOT_FOUND, "The selected programme does not exist."));
		model.addAttribute("programme", programme);
		model.addAttribute("moduleOptions", academicService.choices().modules().stream()
				.filter(module -> module.programmeCode().equals(id)).toList());
		model.addAttribute("offerings", academicService.activeOfferings(id, programme.numYears()));
		return "programmeDetail";
	}

	/** Adds a module to the programme, creating the reusable module the first time its code is used. */
	@RequestMapping(value="/display/id/{id}/modules", method=RequestMethod.POST)
	public String addModule(@PathVariable String id, @RequestParam("moduleCode") String moduleCode,
			@RequestParam(value = "moduleName", required = false) String moduleName,
			RedirectAttributes redirectAttributes){
		try {
			academicService.addModuleToProgramme(id, moduleCode.trim(), moduleName == null ? null : moduleName.trim());
			redirectAttributes.addFlashAttribute("message", "Module " + moduleCode.trim() + " has been added to programme " + id);
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("message", e.getMessage());
			redirectAttributes.addFlashAttribute("flashType", "error");
		}
		redirectAttributes.addAttribute("id", id);
		return "redirect:/admin/programme/display/id/{id}";
	}

	@RequestMapping(value="/delete/{programmeId}",method=RequestMethod.POST)
	public String delete(@PathVariable String programmeId,ModelMap model){
		try {
			boolean archived = academicService.removeProgramme(programmeId);
			model.addAttribute("message", archived
					? "Programme "+programmeId+" has module offerings or students, so it has been archived and its history preserved"
					: "Programme "+programmeId+" has been deleted");
		} catch (IllegalArgumentException e) {
			model.addAttribute("message", e.getMessage());
		}
		addProgrammePage(model, false, 0);
		return "displayProgrammes";
	}

	@RequestMapping(value="/restore/{programmeId}",method=RequestMethod.POST)
	public String restore(@PathVariable String programmeId,ModelMap model){
		try {
			academicService.restoreProgramme(programmeId);
			model.addAttribute("message", "Programme "+programmeId+" has been restored. Check its coordinator");
		} catch (IllegalArgumentException e) {
			model.addAttribute("message", e.getMessage());
		}
		addProgrammePage(model, false, 0);
		return "displayProgrammes";
	}

	/** Update of a programme's name, duration (extend only) and coordinator, used by the Edit popup. */
	@RequestMapping(value="/update",method=RequestMethod.POST)
	public String update(@RequestParam("programmeId") String programmeId,
			@RequestParam("programmeName") String programmeName, @RequestParam("numYears") int numYears,
			@RequestParam(value = "coordinatorId", required = false) String coordinatorId, ModelMap model){
		try {
			academicService.updateProgramme(programmeId, programmeName, numYears, coordinatorId);
			model.addAttribute("message", "Programme " + programmeId + " has been modified");
		} catch (IllegalArgumentException e) {
			model.addAttribute("message", "Modification of programme " + programmeId + " failed: " + e.getMessage());
		}
		addProgrammePage(model, false, 0);
		return "displayProgrammes";
	}

	@RequestMapping(value="/addProg",method=RequestMethod.POST)
	public String addProgramme(@RequestParam("programmeId") String programmeId,
			@RequestParam("programmeName") String programmeName, @RequestParam("numYears") int numYears,
			@RequestParam(value = "coordinatorId", required = false) String coordinatorId, ModelMap model){
		try{
			academicService.createProgramme(programmeId.trim(), programmeName.trim(), numYears,
					coordinatorId == null || coordinatorId.isBlank() ? null : coordinatorId);
			model.addAttribute("message", "Programme " + programmeName.trim() + " (" + programmeId.trim() + ") has been added");
		}catch(IllegalArgumentException e ){
			model.addAttribute("message", "Creation of new programme failed: " + e.getMessage());
		}
		addProgrammePage(model, false, 0);
		return "displayProgrammes";
	}
}
