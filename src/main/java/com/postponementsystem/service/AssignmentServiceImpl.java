package com.postponementsystem.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.ModuleAssignment;
import com.postponementsystem.domain.ProgrammeAssignment;
import com.postponementsystem.repository.AssignmentDAO;
import com.postponementsystem.repository.LecturerDAO;

@Service
@Transactional(readOnly = true)
public class AssignmentServiceImpl implements AssignmentService {

	@Autowired
	private AssignmentDAO assignmentDAO;
	@Autowired
	private LecturerDAO lecturerDAO;

	private void requireAdministrator() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.isAuthenticated() && authentication.getAuthorities() != null) {
			for (GrantedAuthority granted : authentication.getAuthorities()) {
				if ("ROLE_ADMIN".equals(granted.getAuthority())) {
					return;
				}
			}
		}
		throw new AccessDeniedException("Administrator access is required to manage assignments.");
	}

	private void requireLecturerExists(String lecturerId) {
		if (lecturerId == null || lecturerId.trim().isEmpty()) {
			throw new IllegalArgumentException("Select a lecturer.");
		}
		try {
			lecturerDAO.getLecturer(lecturerId);
		} catch (EmptyResultDataAccessException e) {
			throw new IllegalArgumentException("The selected lecturer does not exist.");
		}
	}

	@Override
	public List<ProgrammeAssignment> listProgrammeAssignments() {
		requireAdministrator();
		return assignmentDAO.listProgrammeAssignments();
	}

	@Override
	public ProgrammeAssignment getProgrammeAssignment(String programmeId) {
		requireAdministrator();
		return assignmentDAO.getProgrammeAssignment(programmeId);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void assignProgrammeCoordinator(String programmeId, String lecturerId) {
		requireAdministrator();
		requireLecturerExists(lecturerId);
		if (assignmentDAO.setProgrammeCoordinator(programmeId, lecturerId) < 1) {
			throw new IllegalArgumentException("The selected programme does not exist.");
		}
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void removeProgrammeAssignment(String programmeId) {
		requireAdministrator();
		if (assignmentDAO.setProgrammeCoordinator(programmeId, null) < 1) {
			throw new IllegalArgumentException("The selected programme does not exist.");
		}
	}

	@Override
	public List<ModuleAssignment> listModuleAssignments(String programmeId) {
		requireAdministrator();
		return assignmentDAO.listModuleAssignments(programmeId);
	}

	@Override
	public ModuleAssignment getModuleAssignment(int crnNumber) {
		requireAdministrator();
		return assignmentDAO.getModuleAssignment(crnNumber);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void assignModuleLecturer(int crnNumber, String lecturerId) {
		requireAdministrator();
		requireLecturerExists(lecturerId);
		if (assignmentDAO.setModuleLecturer(crnNumber, lecturerId) != 1) {
			throw new IllegalArgumentException("The selected module does not exist.");
		}
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void removeModuleAssignment(int crnNumber) {
		requireAdministrator();
		if (assignmentDAO.setModuleLecturer(crnNumber, null) != 1) {
			throw new IllegalArgumentException("The selected module does not exist.");
		}
	}
}
