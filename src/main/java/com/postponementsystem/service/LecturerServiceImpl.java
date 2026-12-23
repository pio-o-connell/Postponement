package com.postponementsystem.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.exceptions.RecordInUseException;
import com.postponementsystem.repository.PostponementDAO;
import com.postponementsystem.repository.LecturerDAO;

@Service
@Transactional(readOnly = true)
public class LecturerServiceImpl implements LecturerService {

	@Autowired
	private LecturerDAO lecturerDAO;
	@Autowired(required = false)
	private PostponementDAO postponementDAO;
	
	@Override
	public void setLecturerDAO(LecturerDAO lecturerDAO) {
		this.lecturerDAO = lecturerDAO;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void createLecturer(String lectId, String firstName,
			String lastName, String email) {
		lecturerDAO.createLecturer(lectId, firstName, lastName, email);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateLecturer(String id, String firstname, String lastname,
			String email) {
		lecturerDAO.updateLecturer(id, firstname, lastname, email);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateLecturer(String id, String lastname) {
		lecturerDAO.updateLecturer(id, lastname);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void deleteLecturer(String lectId) {
		if (postponementDAO != null && postponementDAO.countPostponementsReferencingLecturer(lectId) > 0) {
			throw new RecordInUseException("Lecturer " + lectId
					+ " is referenced by postponement applications or decisions. The history must be preserved, "
					+ "so the lecturer cannot be deleted. Reassign the applications first.");
		}
		lecturerDAO.deleteLecturer(lectId);
	}

	@Override
	public List<Lecturer> listArchivedLecturers() {
		return lecturerDAO.listArchivedLecturers();
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public boolean removeLecturer(String lectId) {
		if (postponementDAO != null && postponementDAO.countPostponementsReferencingLecturer(lectId) > 0) {
			lecturerDAO.setLecturerArchived(lectId, true);
			return true;
		}
		lecturerDAO.deleteLecturer(lectId);
		return false;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void restoreLecturer(String lectId) {
		lecturerDAO.setLecturerArchived(lectId, false);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void createMultipleLecturers(List<Lecturer> lecturers) {
		lecturerDAO.createMultipleLecturers(lecturers);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void deleteMultipleLecturers(List<Lecturer> lecturers) {
		lecturerDAO.deleteMultipleLecturers(lecturers);

	}

	@Override
	public Lecturer getLecturer(String id) {
		return lecturerDAO.getLecturer(id);
	}

	@Override
	public List<Lecturer> listLecturers() {
		return lecturerDAO.listLecturers();
	}

	@Override
	public PagedResult<Lecturer> listLecturers(boolean archived, int page, int pageSize) {
		int safePage = Math.max(0, page);
		int safePageSize = Math.max(1, Math.min(pageSize, 100));
		long total = lecturerDAO.countLecturers(archived);
		int totalPages = (int) ((total + safePageSize - 1) / safePageSize);
		if (totalPages > 0 && safePage >= totalPages) {
			safePage = totalPages - 1;
		}
		return new PagedResult<Lecturer>(lecturerDAO.listLecturers(archived, safePage * safePageSize, safePageSize),
				safePage, safePageSize, total);
	}

}

