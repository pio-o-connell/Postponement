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
import com.postponementsystem.domain.Programme;
import com.postponementsystem.domain.Student;
import com.postponementsystem.exceptions.RecordInUseException;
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
	LecturerService lecturerService;
	@Autowired
	StudentService studentService;
	@Autowired
	PostponementService postponementService;

	
	@RequestMapping(value="/listall",method=RequestMethod.GET)
	public String listAll(@RequestParam(value = "archived", required = false, defaultValue = "false") boolean archived,
			ModelMap model){
		List<Programme> progList = archived ? programmeService.listArchivedProgrammes() : programmeService.listProgrammes();
		model.addAttribute("showArchived", archived);
		model.addAttribute("programmes", progList);//add this info to model to display in jsp with attribute programmes
		model.addAttribute("message", "List of all programmes");
		model.addAttribute("lecturers", lecturerService.listLecturers());
		return "displayProgrammes";//return a view name displayProgrammes
	}

	
	@RequestMapping(value= "/display/id/{id}", method = RequestMethod.GET)
	public String displayProgrammeById(@PathVariable String id, ModelMap model){
		Programme programme = programmeService.getProgramme(id);
		model.addAttribute("message", "Programme "+ id );
		model.addAttribute("programmeId", programme.getProgrammeId());
		model.addAttribute("numYears", programme.getNumYears());
		model.addAttribute("coordinatorId", programme.getCoordinatorId());
		model.addAttribute("progYear", programme.getProgYear());

		ArrayList<Postponement> postponementList = new ArrayList<Postponement>();
		try {
			List<Postponement> postponementDBList = postponementService.listPostponementsByProgramme(id);
			for(Postponement postponement: postponementDBList){
				postponementList.add(postponement);
			}
		} catch (Exception e) {
			System.out.println("No postponements");
			
		} 
		model.addAttribute("postponements",postponementList);

		return "displayProgramme";
	}



	@RequestMapping(value="/delete/{programmeId}",method=RequestMethod.POST)
	public String delete(@PathVariable String programmeId,ModelMap model){
		try {
			boolean archived = programmeService.removeProgramme(programmeId);
			model.addAttribute("programmes", programmeService.listProgrammes());
			model.addAttribute("message", archived
					? "Programme "+programmeId+" has postponement applications, so it has been archived and its history preserved"
					: "Programme list after deleting programme Id "+programmeId);
		} catch (RecordInUseException e) {
			model.addAttribute("programmes", programmeService.listProgrammes());
			model.addAttribute("message", e.getMessage());
		}
		model.addAttribute("lecturers", lecturerService.listLecturers());
		return "displayProgrammes";
	}

	@RequestMapping(value="/restore/{programmeId}",method=RequestMethod.POST)
	public String restore(@PathVariable String programmeId,ModelMap model){
		programmeService.restoreProgramme(programmeId);
		model.addAttribute("programmes", programmeService.listProgrammes());
		model.addAttribute("message", "Programme "+programmeId+" has been restored. Check its coordinator on the Assignments screen");
		model.addAttribute("lecturers", lecturerService.listLecturers());
		return "displayProgrammes";
	}

	/** Update of a programme's editable details (years, programme year and coordinator), used by the Edit popup. */
	@RequestMapping(value="/update",method=RequestMethod.POST)
	public String update(@RequestParam("programmeId") String programmeId, @RequestParam("numYears") int numYears,
			@RequestParam("progYear") int progYear,
			@RequestParam(value = "coordinatorId", required = false) String coordinatorId, ModelMap model){
		if (numYears < 1 || numYears > 5 || progYear < 1 || progYear > 10) {
			model.addAttribute("message", "Modification of programme " + programmeId
					+ " failed: the number of years must be 1 to 5 and the programme year 1 to 10.");
		} else {
			try {
				programmeService.updateProgramme(programmeId, numYears, progYear,
						coordinatorId == null || coordinatorId.isEmpty() ? null : coordinatorId);
				model.addAttribute("message", "Programme " + programmeId + " has been modified");
			} catch (Exception e) {
				model.addAttribute("message", "Modification of programme " + programmeId + " has failed");
			}
		}
		model.addAttribute("programmes", programmeService.listProgrammes());
		model.addAttribute("lecturers", lecturerService.listLecturers());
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
	public String displayNewProgramme(@ModelAttribute("newProgramme")  @Valid  Programme newProgramme,BindingResult result, ModelMap model){//a new Programme with key newProgramme passed back

		if(result.hasErrors())
			return "newProgramme";

		model.addAttribute("programmeId",newProgramme.getProgrammeId());//add attribute from getProgrammeId() of newProgramme passed back to key programmeId
		model.addAttribute("numYears",newProgramme.getNumYears());//add attribute from getNumYears() of newProgramme passed back to key numYears
		model.addAttribute("coordinatorId",newProgramme.getCoordinatorId());//add attribute from getCoordinatorId() of newProgramme passed back to key coordinatorId
		model.addAttribute("progYear",newProgramme.getProgYear());//add attribute fromgetProgYear() of newProgramme passed back to key progYear
		//model.addAttribute("message", "A new programme has been created shown below");
		String jan="Jan";//since new Programmme will begin in Jan 
		try{
			programmeService.createProgramme(newProgramme.getProgrammeId(), newProgramme.getNumYears(),
					newProgramme.getCoordinatorId(), jan);//all attributes passed back added to overloaded constructor to create a new instance of programme
			model.addAttribute("message", "Programme " + newProgramme.getProgrammeId()+ " has been added");
			model.addAttribute("programmes", programmeService.listProgrammes());
		}catch(Exception e ){
			model.addAttribute("message", "Creation of new programme failed.");
			model.addAttribute("programmes", programmeService.listProgrammes());
			
		}
		model.addAttribute("lecturers", lecturerService.listLecturers());

		return "displayProgrammes";//passing logical view name and model
	}

	
	@RequestMapping(value="/remove",method=RequestMethod.GET)
	public String removeProgramme(ModelMap model){
		model.addAttribute("removeProgramme", new Programme());//add this new blank Programme instance to model
		return "removeProgramme";//passing logical view name and model
	}

	
	@RequestMapping(value="/deleteProg",method=RequestMethod.POST)
	public String deleteProgramme(@ModelAttribute("removeProgramme")   Programme removeProgramme, ModelMap model){//the  Programme with key removeProgramme passed back 
		model.addAttribute("deletedProg", removeProgramme.getProgrammeId());//add attribute from getProgrammeId() of removeProgramme passed back to key deletedProg

		try{
			//programmeDAO.deleteProgramme(removeProgramme.getProgrammeId());//passing value retreived back to be deleted
			List<Programme> progList =programmeService.deleteProgramme(removeProgramme.getProgrammeId());//get list of programmes after the delete action
			model.addAttribute("programmes", progList);//adding list of programmes to model
			model.addAttribute("message", "Programme list after deleting "+removeProgramme.getProgrammeId());
			if(!(removeProgramme.getProgrammeId().length()==11))
				model.addAttribute("message", "No programme deleted as none selected");
			//return "displayProgAfterDelete";//passing logical view name and model
			return "displayProgrammes";//passing logical view name and model

		}catch(Exception e ){
			
		}
		return null;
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


