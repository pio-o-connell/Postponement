package com.postponementsystem.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Module;
import com.postponementsystem.domain.Registration;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.exceptions.RecordInUseException;
import com.postponementsystem.repository.PostponementDAO;
import com.postponementsystem.repository.ModuleDAO;

@Service
@Transactional(readOnly = true)
public class ModuleServiceImpl implements ModuleService {

	@Autowired
	private ModuleDAO moduleDAO;
	@Autowired(required = false)
	private PostponementDAO postponementDAO;
	@Autowired(required = false)
	private AcademicStructureService academicService;
	private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(ModuleServiceImpl.class);
	
	@Override
	public void setModuleDAO(ModuleDAO moduleDAO) {
		this.moduleDAO = moduleDAO;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void createModule(String moduleId, int crnNumber, String name,
			String lectId, String semesterId) {
		moduleDAO.createModule(moduleId, crnNumber, name, lectId, semesterId);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateModuleName(String id, int crn, String name) {
		moduleDAO.updateModuleName(id, crn, name);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void deleteModule(String moduleId, int crnNumber) {
		if (postponementDAO != null && postponementDAO.countPostponementsReferencingModule(moduleId) > 0) {
			throw new RecordInUseException("Module " + moduleId
					+ " has postponement applications. Their decision history must be preserved, so the module cannot be deleted.");
		}
		moduleDAO.deleteModule(moduleId, crnNumber);
	}

	@Override
	public List<Module> listArchivedModules() {
		return moduleDAO.listArchivedModules();
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public boolean removeModule(String moduleId, int crnNumber) {
		if (postponementDAO != null && postponementDAO.countPostponementsReferencingModule(moduleId) > 0) {
			moduleDAO.setModuleArchived(moduleId, crnNumber, true);
			return true;
		}
		moduleDAO.deleteModule(moduleId, crnNumber);
		return false;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void restoreModule(String moduleId, int crnNumber) {
		moduleDAO.setModuleArchived(moduleId, crnNumber, false);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateModule(String moduleId, int crnNumber, String name, String lectId, String semesterId) {
		moduleDAO.updateModule(moduleId, crnNumber, name, lectId, semesterId);
	}

	@Override
	public Module getModuleByCrn(int crnNumber) {
		return moduleDAO.getModuleByCrn(crnNumber);

	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void createMultipleModules(List<Module> modules) {
		moduleDAO.createMultipleModules(modules);

	}

	@Override
	public Module getModule(String moduleId, int crnNumber) {
		return moduleDAO.getModule(moduleId, crnNumber);
	}

	@Override
	public Module getModuleByName(String name, int crnNumber) {
		return moduleDAO.getModuleByName(name, crnNumber);
	}

	@Override
	public List<Module> listStudentModules(String studId) {
		return moduleDAO.listStudentModules(studId);
	}

	@Override
	public List<Registration> listStudentRegistrations(String studId) {
		return moduleDAO.listStudentRegistrations(studId);
	}

	@Override
	public List<Registration> listStudentRegistrationsForStudents(List<String> studentIds) {
		return moduleDAO.listStudentRegistrationsForStudents(studentIds);
	}

	@Override
	public List<Module> listActiveModulesByProgramme(String programmeId) {
		return moduleDAO.listActiveModulesByProgramme(programmeId);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void replaceStudentRegistrations(String studId, String programmeId, List<Integer> crns,
			boolean confirmed) {
		moduleDAO.replaceStudentRegistrations(studId, programmeId, crns, confirmed);
		mirrorRegistrations(studId);
	}

	/** Keeps module_registration in step with the legacy registration table. */
	private void mirrorRegistrations(String studId) {
		if (academicService == null) {
			return;
		}
		List<Integer> crns = moduleDAO.listStudentRegistrations(studId).stream()
				.map(Registration::getCrnNumber).toList();
		List<Integer> missing = academicService.mirrorLegacyRegistrations(studId, crns);
		if (!missing.isEmpty()) {
			logger.warn("Student {} is registered for CRNs {} that have no module offering yet; "
					+ "create them on /admin/academic so they appear in the new model.", studId, missing);
		}
	}

	@Override
	public List<Module> listModulesByLecturer(String lectId) {
		return moduleDAO.listModulesByLecturer(lectId);
	}

	@Override
	public List<Module> listModules() {
		return moduleDAO.listModules();
	}

	@Override
	public PagedResult<Module> listModules(boolean archived, int page) {
		int safePage = Math.max(0, page);
		int safePageSize = PagedResult.PAGE_SIZE;
		long total = moduleDAO.countModules(archived);
		int totalPages = (int) ((total + safePageSize - 1) / safePageSize);
		safePage = totalPages == 0 ? 0 : Math.min(safePage, totalPages - 1);
		return new PagedResult<Module>(moduleDAO.listModules(archived, safePage * safePageSize, safePageSize),
				safePage, safePageSize, total);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void registerStudentForModule(String studId, int crnNumber) {
		moduleDAO.registerStudentForModule(studId, crnNumber);
		mirrorRegistrations(studId);
	}

	@Override
	public List<Module> listModulesByStudentId(String studId) {
		return moduleDAO.listModulesByStudentId(studId);
	}

	@Override
	public List<Module> listModulesById(String moduleId) {
		return moduleDAO.listModulesById(moduleId);
	}

}

