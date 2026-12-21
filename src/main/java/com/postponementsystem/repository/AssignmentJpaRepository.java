package com.postponementsystem.repository;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.ModuleAssignment;
import com.postponementsystem.domain.ProgrammeAssignment;

/** JPA/Hibernate implementation of the module-lecturer and programme-coordinator assignment queries. */
@Repository
@Transactional(readOnly = true)
public class AssignmentJpaRepository extends AbstractJpaRepository implements AssignmentDAO {

	private static final String MODULE_SELECT = "select m.moduleId, m.crnNumber, m.name, m.lectId, sem.programmeId, "
			+ "l.firstName, l.lastName from ModuleOffering m left join m.semester sem left join m.lecturer l "
			+ "where m.archivedAt is null ";

	/** Groups the programme year records by programme code. */
	private Map<String, ProgrammeAssignment> programmes() {
		Map<String, ProgrammeAssignment> byProgramme = new LinkedHashMap<String, ProgrammeAssignment>();
		Map<String, String> firstCoordinators = new LinkedHashMap<String, String>();
		List<Object[]> rows = em.createQuery("select p.programmeId, p.coordinatorId, l.firstName, l.lastName "
				+ "from Programme p left join p.coordinator l where p.archivedAt is null order by p.programmeId",
				Object[].class).getResultList();
		for (Object[] row : rows) {
			String programme = ProgrammeAssignment.programmeOf((String) row[0]);
			String coordinator = (String) row[1];
			ProgrammeAssignment assignment = byProgramme.get(programme);
			if (assignment == null) {
				assignment = new ProgrammeAssignment();
				assignment.setProgrammeId(programme);
				assignment.setCoordinatorId(coordinator);
				assignment.setCoordinatorName(name((String) row[2], (String) row[3]));
				assignment.setYearCount(1);
				byProgramme.put(programme, assignment);
				firstCoordinators.put(programme, coordinator);
			} else {
				assignment.setYearCount(assignment.getYearCount() + 1);
				String first = firstCoordinators.get(programme);
				if (first == null ? coordinator != null : !first.equals(coordinator)) {
					assignment.setMixed(true);
					assignment.setCoordinatorName("Different coordinators per year");
				}
			}
		}
		return byProgramme;
	}

	private List<String> yearRecords(String programme) {
		List<String> ids = new ArrayList<String>();
		for (String id : em.createQuery("select p.programmeId from Programme p where p.archivedAt is null",
				String.class).getResultList()) {
			if (ProgrammeAssignment.programmeOf(id).equals(programme)) {
				ids.add(id);
			}
		}
		return ids;
	}

	private static ModuleAssignment moduleAssignment(Object[] row) {
		ModuleAssignment assignment = new ModuleAssignment();
		assignment.setModuleId((String) row[0]);
		assignment.setCrnNumber(((Number) row[1]).intValue());
		assignment.setModuleName((String) row[2]);
		assignment.setYearProgrammeId((String) row[4]);
		assignment.setProgrammeId(ProgrammeAssignment.programmeOf((String) row[4]));
		assignment.setLecturerId((String) row[3]);
		assignment.setLecturerName(name((String) row[5], (String) row[6]));
		return assignment;
	}

	@Override
	public List<ProgrammeAssignment> listProgrammeAssignments() {
		return new ArrayList<ProgrammeAssignment>(programmes().values());
	}

	@Override
	public ProgrammeAssignment getProgrammeAssignment(String programmeId) {
		return programmes().get(programmeId);
	}

	@Override
	@Transactional
	public int setProgrammeCoordinator(String programmeId, String lecturerId) {
		int updated = 0;
		for (String yearRecord : yearRecords(programmeId)) {
			updated += execute(em.createQuery("update Programme p set p.coordinatorId = :lecturer "
					+ "where p.programmeId = :id").setParameter("lecturer", lecturerId).setParameter("id", yearRecord));
		}
		return updated;
	}

	@Override
	public List<ModuleAssignment> listModuleAssignments(String programmeId) {
		List<Object[]> rows = em.createQuery(MODULE_SELECT + "order by sem.programmeId, m.name, m.crnNumber",
				Object[].class).getResultList();
		List<ModuleAssignment> filtered = new ArrayList<ModuleAssignment>();
		for (Object[] row : rows) {
			ModuleAssignment assignment = moduleAssignment(row);
			if (programmeId == null || programmeId.trim().isEmpty() || programmeId.equals(assignment.getProgrammeId())) {
				filtered.add(assignment);
			}
		}
		return filtered;
	}

	@Override
	public ModuleAssignment getModuleAssignment(int crnNumber) {
		List<Object[]> rows = em.createQuery(MODULE_SELECT + "and m.crnNumber = :crn", Object[].class)
				.setParameter("crn", crnNumber).getResultList();
		return rows.isEmpty() ? null : moduleAssignment(rows.get(0));
	}

	@Override
	@Transactional
	public int setModuleLecturer(int crnNumber, String lecturerId) {
		return execute(em.createQuery("update ModuleOffering m set m.lectId = :lecturer where m.crnNumber = :crn")
				.setParameter("lecturer", lecturerId).setParameter("crn", crnNumber));
	}
}
