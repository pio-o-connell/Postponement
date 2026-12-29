package com.postponementsystem.controllers;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.domain.Programme;
import com.postponementsystem.domain.Student;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.dto.ProgrammeRow;
import com.postponementsystem.service.AcademicStructureService;
import com.postponementsystem.service.PostponementService;
import com.postponementsystem.service.LecturerService;
import com.postponementsystem.service.ProgrammeService;
import com.postponementsystem.service.StudentService;


@Controller
@RequestMapping("/admin/programme")
public class ProgrammeController {

	/** The programmeDAO autowired by type. */
	@Autowired
	ProgrammeService programmeService;
	@Autowired
	AcademicStructureService academicService;
	@Autowired
	LecturerService lecturerService;
	@Autowired
	StudentService studentService;
	@Autowired
	PostponementService postponementService;

	
	@RequestMapping(value="/listall",method=RequestMethod.GET)
	public String listAll(@RequestParam(value = "archived", required = false, defaultValue = "false") boolean archived,
			@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			ModelMap model){
		addProgrammePage(model, archived, page);
		return "displayProgrammes";//return a view name displayProgrammes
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

	
	@RequestMapping(value="/addNew",method=RequestMethod.GET)
	public String addNewProgramme(ModelMap model){
		List<Lecturer> listLecturers = lecturerService.listLecturers();
		model.addAttribute("coordinatorList",listLecturers );
		model.addAttribute("newProgramme", new Programme());//add this new blank Programme instance to model
		return "newProgramme";//passing logical view name and model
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

	
	@RequestMapping(value="/remove",method=RequestMethod.GET)
	public String removeProgramme(ModelMap model){
		model.addAttribute("removeProgramme", new Programme());//add this new blank Programme instance to model
		return "removeProgramme";//passing logical view name and model
	}

	
	@RequestMapping(value="/deleteProg",method=RequestMethod.POST)
	public String deleteProgramme(@ModelAttribute("removeProgramme")   Programme removeProgramme, ModelMap model){//the  Programme with key removeProgramme passed back 
		String programmeId = removeProgramme.getProgrammeId();
		model.addAttribute("deletedProg", programmeId);
		if (programmeId == null || programmeId.trim().isEmpty()) {
			model.addAttribute("message", "No programme deleted as none selected");
		} else {
			boolean archived = programmeService.removeProgramme(programmeId);
			model.addAttribute("message", archived
					? "Programme " + programmeId + " has postponement applications, so it has been archived and its history preserved"
					: "Programme list after deleting " + programmeId);
		}
		addProgrammePage(model, false, 0);
		return "displayProgrammes";
	}

	
	@RequestMapping(value="/ofStudent",method=RequestMethod.GET)
	public String getStudentsProgrammeForm(ModelMap model){
		List<Student> studentIdList = studentService.listStudents();
		model.addAttribute("studentIdList", studentIdList);
		model.addAttribute("progOfStudent", new Student());
		return "studentsProgForm";

	}


	@RequestMapping(value="/studentsProg",method=RequestMethod.POST)
	public String getStudentsProgramme(@ModelAttribute("progOfStudent")Student student, ModelMap model){//the  Programme with key removeProgramme passed back 
		model.addAttribute("studentId", student.getStudentId());//add attribute from getProgrammeId() of removeProgramme passed back to key deletedProg

		try{
			String studentsProgId = programmeService.getStudentProgrammeId( student.getStudentId());
			Programme studentsProg = programmeService.getProgramme(studentsProgId);
			model.addAttribute("programmeId",studentsProg.getProgrammeId());//add attribute from getProgrammeId() of newProgramme passed back to key programmeId
			model.addAttribute("numYears",studentsProg.getNumYears());//add attribute from getNumYears() of newProgramme passed back to key numYears
			model.addAttribute("coordinatorId",studentsProg.getCoordinatorId());//add attribute from getCoordinatorId() of newProgramme passed back to key coordinatorId
			model.addAttribute("progYear",studentsProg.getProgYear());//add attribute fromgetProgYear() of newProgramme passed back to key progYear
			model.addAttribute("message","Programme of student with Id "+student.getStudentId());
			//model.addAttribute("studentsProg", studentsProg);
			//return "displayStudentsProgramme";
			return "displayProgramme";

		}catch(Exception e ){
			

		}
		return null;
	}


	@RequestMapping(value="/details",method=RequestMethod.GET)
	public String progDetailsForm(ModelMap model){
		List<Programme> progList = programmeService.listProgrammes();//implementing class queries database
		model.addAttribute("programmes", progList);//add this info to model to display in jsp with attribute programmes
		model.addAttribute("aProgramme", new Programme());
		return "aProgForm";
	}

	
	@RequestMapping(value="/displayAProg",method=RequestMethod.POST)
	public String getAProgramme(@ModelAttribute("aProgramme")Programme aProgramme, ModelMap model){//the  Programme with key removeProgramme passed back 

		try{

			Programme theProgramme = programmeService.getProgramme(aProgramme.getProgrammeId());
			model.addAttribute("programmeId",theProgramme.getProgrammeId());//add attribute from getProgrammeId() of newProgramme passed back to key programmeId
			model.addAttribute("numYears",theProgramme.getNumYears());//add attribute from getNumYears() of newProgramme passed back to key numYears
			model.addAttribute("coordinatorId",theProgramme.getCoordinatorId());//add attribute from getCoordinatorId() of newProgramme passed back to key coordinatorId
			model.addAttribute("progYear",theProgramme.getProgYear());//add attribute fromgetProgYear() of newProgramme passed back to key progYear
			model.addAttribute("message", "Details of Programme "+theProgramme.getProgrammeId()+" shown below");

			return "displayProgramme";

		}catch(Exception e ){
			

		}
		return null;
	}
	
	@RequestMapping(value="/modifyProg",method=RequestMethod.GET)
	public String modifyProgDetailsForm(ModelMap model){
		model.addAttribute("aProgToModify", new Programme());
		return "aModifyProgForm";
	}
	
	@RequestMapping(value="/displayAProgToModify",method=RequestMethod.POST)
	public String getAProgrammeToModify(@ModelAttribute("aProgToModify")Programme aProgramme, ModelMap model){//the  Programme with key removeProgramme passed back 

		try{

			Programme theProgramme = programmeService.getProgramme(aProgramme.getProgrammeId());
			model.addAttribute("programmeId",theProgramme.getProgrammeId());//add attribute from getProgrammeId() of newProgramme passed back to key programmeId
			model.addAttribute("numYears",theProgramme.getNumYears());//add attribute from getNumYears() of newProgramme passed back to key numYears
			model.addAttribute("coordinatorId",theProgramme.getCoordinatorId());//add attribute from getCoordinatorId() of newProgramme passed back to key coordinatorId
			model.addAttribute("progYear",theProgramme.getProgYear());//add attribute fromgetProgYear() of newProgramme passed back to key progYear
			model.addAttribute("modifiedProg",new Programme());

			return "displayTheProgrammeToModify";

		}catch(Exception e ){
			

		}
		return null;
	}


	@RequestMapping(value="/modifiedProg",method=RequestMethod.POST)
	public String displayModifiedProgramme(@ModelAttribute("modifiedProg")Programme modifiedProgramme, ModelMap model){//a new Programme with key newProgramme passed back 
		model.addAttribute("programmeId",modifiedProgramme.getProgrammeId());//add attribute from getProgrammeId() of newProgramme passed back to key programmeId
		model.addAttribute("numYears",modifiedProgramme.getNumYears());//add attribute from getNumYears() of newProgramme passed back to key numYears
		model.addAttribute("coordinatorId",modifiedProgramme.getCoordinatorId());//add attribute from getCoordinatorId() of newProgramme passed back to key coordinatorId
		model.addAttribute("progYear",modifiedProgramme.getProgYear());//add attribute fromgetProgYear() of newProgramme passed back to key progYear
		model.addAttribute("message", "Programme you Modified with Id "+modifiedProgramme.getProgrammeId());
		String jan="Jan";//since new Programmme will begin in Jan 
		try{
			programmeService.updateProgrammeCoordinator( modifiedProgramme.getCoordinatorId(),modifiedProgramme.getProgrammeId());
		}catch(Exception e ){
			

		}

		return "displayProgramme";//passing logical view name and model
	}






}


