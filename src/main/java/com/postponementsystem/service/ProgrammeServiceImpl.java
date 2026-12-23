package com.postponementsystem.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Programme;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.exceptions.RecordInUseException;
import com.postponementsystem.repository.PostponementDAO;
import com.postponementsystem.repository.ProgrammeDAO;

@Service
@Transactional(readOnly = true)
public class ProgrammeServiceImpl implements ProgrammeService {

	@Autowired
	private ProgrammeDAO programmeDAO;
	@Autowired(required = false)
	private PostponementDAO postponementDAO;
	
	public void setProgrammeDAO(ProgrammeDAO programmeDAO){
		this.programmeDAO = programmeDAO;
	}
	
	@Override
	@Transactional(rollbackFor = Exception.class)
	public void createProgramme(String programmeId, int numYears,
			String coordinatorId, String startMonth) {
		programmeDAO.createProgramme(programmeId, numYears, coordinatorId, startMonth);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public List<Programme> deleteProgramme(String programmeId) {
		if (postponementDAO != null && programmeId != null && !programmeId.isEmpty()) {
			for (Programme programme : programmeDAO.listProgrammes()) {
				if (programme.getProgrammeId().startsWith(programmeId)
						&& postponementDAO.countPostponementsReferencingProgramme(programme.getProgrammeId()) > 0) {
					throw new RecordInUseException("Programme " + programme.getProgrammeId()
							+ " has postponement applications. Their decision history must be preserved, "
							+ "so the programme cannot be deleted.");
				}
			}
		}
		return programmeDAO.deleteProgramme(programmeId);
	}

	@Override
	public List<Programme> listArchivedProgrammes() {
		return programmeDAO.listArchivedProgrammes();
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public boolean removeProgramme(String programmeId) {
		if (postponementDAO != null
				&& programmeDAO.hasActiveProgrammesWithPostponementsStartingWith(programmeId)) {
			programmeDAO.setProgrammeArchived(programmeId, true);
			return true;
		}
		programmeDAO.deleteProgrammesStartingWith(programmeId);
		return false;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void restoreProgramme(String programmeId) {
		programmeDAO.setProgrammeArchived(programmeId, false);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateProgramme(String programmeId, int numYears, int progYear, String coordinatorId) {
		programmeDAO.updateProgramme(programmeId, numYears, progYear, coordinatorId);
	}

	@Override
	public String getStudentProgrammeId(String studId) {
		return programmeDAO.getStudentProgrammeId(studId);
	}

	@Override
	public List<Programme> listProgrammes() {
		return programmeDAO.listProgrammes();
	}

	@Override
	public PagedResult<Programme> listProgrammes(boolean archived, int page, int pageSize) {
		int safePage = Math.max(0, page);
		int safePageSize = Math.max(1, Math.min(pageSize, 100));
		long total = programmeDAO.countProgrammes(archived);
		int totalPages = (int) ((total + safePageSize - 1) / safePageSize);
		if (totalPages > 0 && safePage >= totalPages) {
			safePage = totalPages - 1;
		}
		return new PagedResult<Programme>(
				programmeDAO.listProgrammes(archived, safePage * safePageSize, safePageSize),
				safePage, safePageSize, total);
	}

	@Override
	public Programme getProgramme(String progId) {
		return programmeDAO.getProgramme(progId);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Programme updateProgrammeCoordinator(String progId,
			String coordinatorId) {
		return programmeDAO.updateProgrammeCoordinator(progId, coordinatorId);
	}

}

