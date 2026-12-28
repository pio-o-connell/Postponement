package com.postponementsystem.controllers;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.mail.MailException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.Mail;
import com.postponementsystem.domain.Module;
import com.postponementsystem.domain.Programme;
import com.postponementsystem.domain.Student;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.service.PostponementService;
import com.postponementsystem.service.GoogleDriveDocumentStorage;
import com.postponementsystem.service.LecturerService;
import com.postponementsystem.service.ModuleService;
import com.postponementsystem.service.ProgrammeService;
import com.postponementsystem.service.StudentService;
import com.postponementsystem.exceptions.AssignmentMissingException;
import com.postponementsystem.exceptions.FormUploadException;
import com.postponementsystem.exceptions.InvalidPostponementStateException;


@Controller
@RequestMapping("/admin/postponement")
public class PostponementController {

	private static final Logger logger = LoggerFactory.getLogger(PostponementController.class);
	private static final long MAX_DOCUMENT_SIZE = 5L * 1024L * 1024L;

	@Autowired
	PostponementService postponementService;
	@Autowired
	ModuleService moduleService;
	@Autowired
	ProgrammeService programmeService;
	@Autowired
	StudentService studentService;
	@Autowired
	LecturerService lecturerService;
	@Autowired
	private ServletContext servletContext;
	@Autowired
	private Mail mail;
	@Autowired
	private GoogleDriveDocumentStorage driveStorage;
	@Autowired
	private PaymentController paymentController;

	/*
	 * Only these fields may be bound from a submitted form. Identity, lecturer assignment, decision and
	 * routing fields are always derived on the server and can never be set by a request parameter.
	 */
	@InitBinder("postponement")
	public void restrictBoundFields(WebDataBinder binder) {
		binder.setAllowedFields("studentId", "moduleId", "programmeId", "crn", "reason", "file");
	}

	@RequestMapping(value = "/listall", method = RequestMethod.GET)
	public String listAll(@RequestParam(value = "archived", required = false, defaultValue = "false") boolean archived,
			@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			ModelMap model) {
		Date date = new java.util.Date();
		PagedResult<Postponement> postponementPage = postponementService.listPostponementDetails(archived, page);
		model.addAttribute("postponementPage", postponementPage);
		model.addAttribute("postponements", postponementPage.getContent());
		model.addAttribute("students", studentService.listStudents());
		model.addAttribute("lecturers", lecturerService.listLecturers());
		model.addAttribute("registrations", postponementService.listRegistrationChoices());
		model.addAttribute("showArchived", archived);
		model.addAttribute("now", date);
		return "displayPostponements";
	}
	
	
	@RequestMapping(value = "/list/id/{programmeId}", method = RequestMethod.GET)
	public String listPostponementsByProgrammeId(@PathVariable String programmeId, ModelMap model) {
		List<Postponement> listPostponements = postponementService.listPostponementsByProgramme(programmeId);
		model.addAttribute("postponements", listPostponements);
		return "displayPostponements";
	}
	
	
	@RequestMapping(value = "/list/moduleId/{moduleId}", method = RequestMethod.GET)
	public String listPostponementsByModuleId(@PathVariable String moduleId, ModelMap model) {
		List<Postponement> listPostponements = postponementService.listPostponementsByModule(moduleId);
		model.addAttribute("postponements", listPostponements);
		return "displayPostponements";
	}
	
	
	@RequestMapping(value = "/list/coordinatorId/{coordinatorId}", method = RequestMethod.GET)
	public String listPostponementsByCoordinatorId(@PathVariable String coordinatorId, ModelMap model){
		List<Postponement> listPostponements = postponementService.listPostponementsByCoordinatorId(coordinatorId);
		model.addAttribute("postponements", listPostponements);
		model.addAttribute("message", "All postponements for "+ coordinatorId);
		return "displayPostponements";
	}
	
	
	 
	@RequestMapping(value = "/list/unapproved/coordinatorId/{coordinatorId}", method = RequestMethod.GET)
	public String listUnapprovedPostponementsByCoordinatorId(@PathVariable String coordinatorId, ModelMap model){
		List<Postponement> listPostponements = postponementService.listUnapprovedPostponementsByCoordinatorId(coordinatorId);
		model.addAttribute("postponements", listPostponements);
		model.addAttribute("message", "All unapproved postponements for "+ coordinatorId);
		return "displayPostponements";
	}
	
	

	 
	@RequestMapping(value = "/advancedlist", method = RequestMethod.GET)
	public String advancedSearch() {
		return "displayPostponementsByStudent";
	}
	
	
	@RequestMapping(value = "/advancedlist/studentId/{studentId}", method = RequestMethod.GET)
	public String listPostponementsByStudent(@PathVariable String studentId,
			ModelMap model) {
		Date date = new java.util.Date();
		List<Postponement> listPostponements = postponementService.listPostponementsByStudent(studentId);
		model.addAttribute("postponements", listPostponements);
		model.addAttribute("now", date);
		return "displayPostponements";

	}
	
	
	
	
	
	/*This method will display a View for the user to enter his/her student Id*/
	
	@RequestMapping(value = "/addModulePostponementPage1", method = RequestMethod.GET)
	public String addModulePostponementPage1(Principal principal, ModelMap model) {
		requireStudent(principal, null);
		populateModuleForm(principal.getName(), model);
		Postponement postponement = new Postponement();
		postponement.setStudentId(principal.getName());
		model.addAttribute("postponement", postponement);
		return "newModulePostponementPage2";
	}

	private void populateModuleForm(String studentId, ModelMap model) {
		Student student = studentService.getStudent(studentId);
		model.addAttribute("studentFirstName", student.getFirstName());
		model.addAttribute("studentLastName", student.getLastName());
		model.addAttribute("studentId", studentId);
		model.addAttribute("moduleList", moduleService.listStudentModules(studentId));
	}

	private void populateProgrammeForm(String studentId, ModelMap model) {
		Student student = studentService.getStudent(studentId);
		model.addAttribute("studentFirstName", student.getFirstName());
		model.addAttribute("studentLastName", student.getLastName());
		model.addAttribute("studentId", studentId);
		String programmeId = programmeService.getStudentProgrammeId(studentId);
		model.addAttribute("studentProgramme", programmeId);
		model.addAttribute("moduleList", moduleService.listStudentModules(studentId));
	}

	private String submissionMessage(RuntimeException e) {
		if (e instanceof AssignmentMissingException) {
			return e.getMessage();
		}
		if (e instanceof NumberFormatException || e instanceof org.springframework.dao.DataAccessException) {
			return "Creation of postponement failed. Check the selected module and PDF.";
		}
		return "Creation of postponement failed. " + e.getMessage();
	}
	
	/* Once the user enters their student Id, this method will display 
	 * the student's details and their corresponding modules.
	*/	
	
	@RequestMapping(value = "/addModulePostponementPage1", method = RequestMethod.POST)
	public String displayModulePostponementPage1(
			@ModelAttribute("postponement") @Valid Postponement postponement, BindingResult result,
			Principal principal, ModelMap model) {
		requireStudent(principal, postponement.getStudentId());

		if (result.hasErrors()) {
			return "newModulePostponementPage1";
		}
		
		//Get the student's FirstName,LastName and Registered Modules
		try{
		String studentId=principal.getName();
		List<Module> listStudentModules = moduleService.listStudentModules(studentId);
		Student student=studentService.getStudent(studentId);
		model.addAttribute("studentFirstName",student.getFirstName());
		model.addAttribute("studentLastName",student.getLastName());
		model.addAttribute("studentId",studentId);
		model.addAttribute("moduleList",listStudentModules );
		model.addAttribute("postponement", postponement);
		return "newModulePostponementPage2";
		}
		catch(Exception e)
		{
			model.addAttribute("message", "Student ID could not be found, please try again");
			return "newModulePostponementPage1";
		}

	}
	
	/* This method will create the postponement entry for the specfic module.
	*/	
	@RequestMapping(value = "/addModulePostponementPage2", method = RequestMethod.POST)
	public String displayModulePostponementPage2(
			@ModelAttribute("postponement") Postponement postponement,@RequestParam("file") MultipartFile file,
			BindingResult result, Principal principal, ModelMap model, RedirectAttributes redirectAttributes,
			@RequestParam(value = "paymentChoice", required = false) String paymentChoice) {
		requireStudent(principal, postponement.getStudentId());
		if (result.hasErrors()) {
			model.addAttribute("message", "Creation of postponement failed. Check the submitted information.");
			return "displayError";
		}
		if (!validPaymentChoice(paymentChoice)) {
			model.addAttribute("message", "Choose whether to pay now or pay later. Please select your PDF again.");
			populateModuleForm(postponement.getStudentId(), model);
			return "newModulePostponementPage2";
		}

		Module module;
		Student student;
		int crnNumber;
		int postponementId;
		try {
			byte[] document = validateImage(file);
			crnNumber = postponement.getCrn() > 0 ? postponement.getCrn() : Integer.parseInt(postponement.getProgrammeId());
			module = moduleService.getModuleByCrn(crnNumber);
			student = studentService.getStudent(postponement.getStudentId());
			postponementId = postponementService.submitModulePostponement(postponement.getStudentId(), module.getModuleId(),
					crnNumber, postponement.getReason(), document, uploadDirectory());
		} catch (FormUploadException | IllegalArgumentException | AssignmentMissingException
				| org.springframework.dao.EmptyResultDataAccessException e) {
			logger.warn("Module postponement validation failed", e);
			model.addAttribute("message", e instanceof FormUploadException
					? "Creation of postponement failed. Check the selected module and PDF."
					: submissionMessage((RuntimeException) e));
			populateModuleForm(postponement.getStudentId(), model);
			return "newModulePostponementPage2";
		} catch (IOException | DataAccessException e) {
			model.addAttribute("message", "Creation of postponement failed. Please try again.");
			logger.error("Module postponement submission failed", e);
			return "displayError";
		}

		String notice = "Your module postponement application has been saved and is awaiting payment.";
		try {
			mail.sendModulePostponementMail(student.getFirstName() + " " + student.getLastName(),
					student.getStudentId(), module.getModuleId(), crnNumber);
		} catch (MailException e) {
			logger.error("Module postponement committed, but the admissions email failed", e);
			notice = "Postponement saved, but the admissions notification could not be sent. Payment is still required.";
		}
		redirectAttributes.addFlashAttribute("message", notice);
		if ("PAY_NOW".equals(paymentChoice)) {
			return paymentController.pay("MODULE", postponementId, principal, redirectAttributes);
		}
		return "redirect:/student/applications";
	}

	private boolean validPaymentChoice(String paymentChoice) {
		return "PAY_NOW".equals(paymentChoice) || "PAY_LATER".equals(paymentChoice);
	}

	private byte[] validateImage(MultipartFile image) throws IOException {
		if (image == null || image.isEmpty() || image.getSize() > MAX_DOCUMENT_SIZE) {
			throw new FormUploadException("A PDF document up to 5 MB is required.");
		}
		byte[] document = image.getBytes();
		if (document.length < 10 || document[0] != '%' || document[1] != 'P'
				|| document[2] != 'D' || document[3] != 'F' || document[4] != '-') {
			throw new FormUploadException("The uploaded content is not a PDF document.");
		}
		int eofStart = Math.max(0, document.length - 1024);
		boolean hasEndMarker = false;
		for (int i = eofStart; i <= document.length - 5; i++) {
			if (document[i] == '%' && document[i + 1] == '%' && document[i + 2] == 'E'
					&& document[i + 3] == 'O' && document[i + 4] == 'F') {
				hasEndMarker = true;
				break;
			}
		}
		if (!hasEndMarker) {
			throw new FormUploadException("The uploaded PDF is incomplete.");
		}
		return document;
	}

	private Path uploadDirectory() throws IOException {
		if (driveStorage != null && driveStorage.isEnabled()) {
			return null;
		}
		String root = servletContext.getRealPath("/");
		if (root == null) {
			throw new IOException("The deployed application has no filesystem path for uploaded forms.");
		}
		return Paths.get(root, "WEB-INF", "uploadedForms");
	}
	

	
	/*This method will display a View for the user to enter his/her student Id*/
	
	@RequestMapping(value = "/addProgrammePostponementPage1", method = RequestMethod.GET)
	public String addProgrammePostponementPage1(Principal principal, ModelMap model) {
		requireStudent(principal, null);
		Postponement postponement = new Postponement();
		postponement.setStudentId(principal.getName());
		try {
			populateProgrammeForm(principal.getName(), model);
			postponement.setProgrammeId((String) model.get("studentProgramme"));
		} catch (org.springframework.dao.DataAccessException e) {
			model.addAttribute("message", "No programme registration was found for your account.");
			model.addAttribute("programmeRegistrationNotice", true);
		}
		model.addAttribute("postponement", postponement);
		return "newProgrammePostponementPage2";
	}
	
	/* Once the user enters their student Id, this method will display 
	 * the student's details and their corresponding Programme.
	*/	
	
	@RequestMapping(value = "/addProgrammePostponementPage1", method = RequestMethod.POST)
	public String displayProgrammePostponementPage1(
			@ModelAttribute("postponement") @Valid Postponement postponement, BindingResult result,
			Principal principal, ModelMap model) {
		requireStudent(principal, postponement.getStudentId());

		if (result.hasErrors()) {
			return "newProgrammePostponementPage1";
		}
		
		//Get the student's FirstName,LastName and Registered Programme
		try{
		String studentId=principal.getName();
		Student student=studentService.getStudent(studentId);
		model.addAttribute("studentFirstName",student.getFirstName());
		model.addAttribute("studentLastName",student.getLastName());
		model.addAttribute("studentId",studentId);
		model.addAttribute("studentProgramme",programmeService.getStudentProgrammeId(studentId) );
		model.addAttribute("postponement", postponement);
		return "newProgrammePostponementPage2";
		}
		catch(Exception e)
		{
			model.addAttribute("message", "Student ID could not be found, please try again");
			return "newModulePostponementPage1";
		}
		

	}
	
	/* This method will create the postponement entry for the specfic programme and 
	 * all the corresponding modules.
	*/
	@RequestMapping(value = "/addProgrammePostponementPage2", method = RequestMethod.POST)
	public String displayProgrammePostponementPage2(
			@ModelAttribute("postponement") Postponement postponement,@RequestParam("file") MultipartFile file,
			BindingResult result, Principal principal, ModelMap model, RedirectAttributes redirectAttributes,
			@RequestParam(value = "paymentChoice", required = false) String paymentChoice) {
		requireStudent(principal, postponement.getStudentId());

		if (result.hasErrors()) {
			model.addAttribute("message", "Creation of postponement failed. Check the submitted information.");
			return "displayError";
		}
		if (!validPaymentChoice(paymentChoice)) {
			model.addAttribute("message", "Choose whether to pay now or pay later. Please select your PDF again.");
			populateProgrammeForm(postponement.getStudentId(), model);
			return "newProgrammePostponementPage2";
		}
		Student student;
		String programmeId;
		ArrayList<Integer> postponementIds;
		try {
			byte[] document = validateImage(file);
			programmeId = programmeService.getStudentProgrammeId(postponement.getStudentId());
			student = studentService.getStudent(postponement.getStudentId());
			postponementIds = postponementService.submitProgrammePostponement(postponement.getStudentId(), programmeId,
					postponement.getReason(), document, uploadDirectory());
		} catch (FormUploadException | IllegalArgumentException | AssignmentMissingException e) {
			logger.warn("Programme postponement validation failed", e);
			model.addAttribute("message", e instanceof FormUploadException
					? "Creation of postponement failed. Check the selected programme and PDF."
					: submissionMessage((RuntimeException) e));
			try {
				populateProgrammeForm(postponement.getStudentId(), model);
			} catch (DataAccessException lookupFailure) {
				logger.warn("Could not repopulate the programme postponement form", lookupFailure);
			}
			return "newProgrammePostponementPage2";
		} catch (IOException | DataAccessException e) {
			model.addAttribute("message", "Creation of postponement failed. Please try again.");
			logger.error("Programme postponement submission failed", e);
			return "displayError";
		}
		String notice = "Your programme postponement application has been saved and is awaiting payment.";
		try {
			mail.sendProgrammePostponementMail(student.getFirstName() + " " + student.getLastName(),
					student.getStudentId(), programmeId);
		} catch (MailException e) {
			logger.error("Programme postponement committed, but the admissions email failed", e);
			notice = "Postponement saved, but the admissions notification could not be sent. Payment is still required.";
		}
		redirectAttributes.addFlashAttribute("message", notice);
		if ("PAY_NOW".equals(paymentChoice)) {
			try {
				Postponement first = postponementService.getPostponement(postponementIds.get(0));
				if (first == null) throw new IllegalStateException("Saved programme application could not be found.");
				Integer groupId = first.getGroupId();
				if (groupId == null) throw new IllegalStateException("Programme application has no group ID.");
				return paymentController.pay("PROGRAMME", groupId, principal, redirectAttributes);
			} catch (IndexOutOfBoundsException | IllegalStateException | DataAccessException e) {
				logger.error("Programme application saved, but its payment could not be started", e);
				redirectAttributes.addFlashAttribute("message",
						"Your application was saved, but payment could not be started. Please use Pay Now in My Applications.");
			}
		}
		return "redirect:/student/applications";
	}
	

	/* Controlled deletion: the record is archived (hidden, history preserved) rather than physically deleted. */
	@RequestMapping(value= "/delete/id/{id}", method = RequestMethod.POST)
	public String deletePostponement(@PathVariable int id,
			@RequestParam(value = "reason", required = false) String reason,
			RedirectAttributes redirectAttributes){
		try {
			postponementService.archivePostponement(id, reason);
			redirectAttributes.addFlashAttribute("message",
					"Postponement " + id + " has been archived. Its decision history has been preserved.");
		} catch (InvalidPostponementStateException e) {
			redirectAttributes.addFlashAttribute("message", e.getMessage());
		}
		return "redirect:/admin/postponement/listall";
	}
	

	@RequestMapping(value = "/modify/id/{id}", method = RequestMethod.GET) 
	public String modifyPostponement(@PathVariable int id, Principal principal, ModelMap model) {
		Postponement postponementModify=postponementService.getPostponementForViewer(id);
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		boolean administrator = hasAuthority(authentication, "ROLE_ADMIN");
		boolean assignedLecturer = hasAuthority(authentication, "ROLE_LECTURER")
				&& principal.getName().equals(postponementModify.getLectId());
		model.addAttribute("canDecide", postponementModify.isPending() && (administrator || assignedLecturer));
		model.addAttribute("history", postponementService.listHistory(id));
		model.addAttribute("postponement", postponementModify);
		return "modifyPostponementForm";	} 
	
	@RequestMapping(value="/modify/id/{id}/decision", method = RequestMethod.POST)
	public String decidePostponement(@PathVariable int id, @RequestParam("approval") String approval,
			@RequestParam(value="rejectionReason", required=false) String rejectionReason,
			Principal principal, ModelMap model, RedirectAttributes redirectAttributes) {
		if (principal == null) {
			throw new AccessDeniedException("An authenticated lecturer or administrator is required.");
		}
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		String destination = hasAuthority(authentication, "ROLE_ADMIN") ? "redirect:/admin/postponement/listall"
				: "redirect:/lecturer/pending";
		if ("Rejected".equalsIgnoreCase(approval) && (rejectionReason == null || rejectionReason.trim().isEmpty())) {
			redirectAttributes.addFlashAttribute("message",
					"Postponement decision failed: a reason is required when rejecting an application.");
			return "redirect:/admin/postponement/modify/id/" + id;
		}
		try {
			postponementService.decidePostponement(id, principal.getName(), approval, rejectionReason);
		} catch (InvalidPostponementStateException e) {
			redirectAttributes.addFlashAttribute("message", "Postponement decision failed: " + e.getMessage());
			return destination;
		} catch (DataAccessException e) {
			logger.error("Postponement decision failed", e);
			redirectAttributes.addFlashAttribute("message", "Postponement decision failed. Please try again.");
			return destination;
		}
		redirectAttributes.addFlashAttribute("message", "The decision on application " + id + " has been recorded.");
		return destination;
	}
	
	
	
	@RequestMapping(value = "/downloadForm/id/{id}", method = RequestMethod.GET) 
	public @ResponseBody void downloadWithdrawalForm(@PathVariable int id, HttpServletRequest request, HttpServletResponse response) {   
		try {
			Principal principal = request.getUserPrincipal();
			Postponement postponement = postponementService.getPostponement(id);
			assertCanAccessPostponement(principal, postponement);
			if (driveStorage != null && driveStorage.isEnabled()) {
				try (InputStream input = driveStorage.open(postponementService.getDriveFileId(id));
						OutputStream output = response.getOutputStream()) {
					response.setContentType("application/pdf");
					response.setHeader("Content-Disposition",
							String.format("attachment; filename=\"%s.pdf\"", id));
					response.setHeader("X-Content-Type-Options", "nosniff");
					response.setHeader("Cache-Control", "private, no-store");
					input.transferTo(output);
					output.flush();
				}
				return;
			}
			String applicationRoot = servletContext.getRealPath("/");
			if (applicationRoot == null) {
			response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
			return;
			}
			File uploadDirectory = new File(applicationRoot, "WEB-INF/uploadedForms").getCanonicalFile();
			File downloadFile = new File(uploadDirectory, id + ".pdf").getCanonicalFile();
			if (!downloadFile.toPath().startsWith(uploadDirectory.toPath()) || !downloadFile.isFile()) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			return;
			}
			response.setContentType("application/pdf");
			response.setContentLength((int) downloadFile.length());
			response.setHeader("Content-Disposition",
				String.format("attachment; filename=\"%s\"", downloadFile.getName()));
			response.setHeader("X-Content-Type-Options", "nosniff");
			response.setHeader("Cache-Control", "private, no-store");
			try (FileInputStream inputStream = new FileInputStream(downloadFile);
				OutputStream outStream = response.getOutputStream()) {
			byte[] buffer = new byte[8192];
			int bytesRead;
			while ((bytesRead = inputStream.read(buffer)) != -1) {
				outStream.write(buffer, 0, bytesRead);
			}
			outStream.flush();
			}
		} catch (FileNotFoundException e) {
			try {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			} catch (IOException responseError) {
			logger.error("Could not report a missing supporting document", responseError);
			}
		} catch (IOException e) {
			logger.error("Could not read the requested supporting document", e);
			if (!response.isCommitted()) {
			try {
				response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
			} catch (IOException responseError) {
				logger.error("Could not report a supporting-document download failure", responseError);
			}
			}
		}
	} 

	private void requireStudent(Principal principal, String submittedStudentId) {
		if (principal == null || principal.getName() == null
				|| (submittedStudentId != null && !principal.getName().equals(submittedStudentId))) {
			throw new AccessDeniedException("Students may submit or view only their own postponements.");
		}
	}

	private void assertCanAccessPostponement(Principal principal, Postponement postponement) {
		if (principal == null || postponement == null) {
			throw new AccessDeniedException("An authenticated user with permission is required.");
		}
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (hasAuthority(authentication, "ROLE_ADMIN")) {
			return;
		}
		if (hasAuthority(authentication, "ROLE_LECTURER")
				&& (principal.getName().equals(postponement.getLectId())
						|| principal.getName().equals(postponement.getDecisionLecturerId()))) {
			return;
		}
		if (hasAuthority(authentication, "ROLE_LECTURER") && postponement.getGroupId() != null) {
			com.postponementsystem.domain.ProgrammeApplication application =
					postponementService.getProgrammeApplication(postponement.getGroupId());
			if (application != null && principal.getName().equals(application.getCoordinatorId())) {
				return;
			}
		}
		if (hasAuthority(authentication, "ROLE_USER")
				&& principal.getName().equals(postponement.getStudentId())) {
			return;
		}
		throw new AccessDeniedException("You are not authorised to access this postponement.");
	}

	private boolean hasAuthority(Authentication authentication, String authority) {
		if (authentication == null || authentication.getAuthorities() == null) {
			return false;
		}
		for (org.springframework.security.core.GrantedAuthority granted : authentication.getAuthorities()) {
			if (authority.equals(granted.getAuthority())) {
				return true;
			}
		}
		return false;
	}
	
	
}
