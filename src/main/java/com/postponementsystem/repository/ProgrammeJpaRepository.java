package com.postponementsystem.repository;

import java.util.Date;
import java.util.List;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Programme;
import com.postponementsystem.domain.Semester;

/** JPA/Hibernate implementation of the programme persistence operations (EntityManager based). */
@Repository
@Transactional(readOnly = true)
public class ProgrammeJpaRepository extends AbstractJpaRepository implements ProgrammeDAO {

	/** Creates one programme record (and its two semesters) for each year, e.g. KCLDC_Y1 ... KCLDC_Y4. */
	@Override
	@Transactional
	public void createProgramme(String programmeId, int numYears, String coordinatorId, String startMonth) {
		for (int x = 0; x < numYears; x++) {
			int progYear = x + 1;
			String programmeIdFormatted = programmeId + "_Y" + progYear;
			String semesterId1 = programmeIdFormatted + "_S1";
			String semesterId2 = programmeIdFormatted + "_S2";

			Programme programme = new Programme(programmeIdFormatted, numYears, coordinatorId, progYear);
			insert(programme);

			if ("Sept".equals(startMonth)) {
				insert(new Semester(semesterId1, programmeIdFormatted, "Sept", "Dec"));
				insert(new Semester(semesterId2, programmeIdFormatted, "Jan", "May"));
			} else if ("Jan".equals(startMonth)) {
				insert(new Semester(semesterId1, programmeIdFormatted, "Jan", "May"));
				insert(new Semester(semesterId2, programmeIdFormatted, "Sept", "Dec"));
			}
		}
	}

	@Override
	@Transactional
	public List<Programme> deleteProgramme(String programmeId) {
		deleteProgrammesStartingWith(programmeId);
		return listProgrammes();
	}

	@Override
	public boolean hasActiveProgrammesWithPostponementsStartingWith(String programmeId) {
		if (programmeId == null || programmeId.isEmpty()) {
			return false;
		}
		Long matching = em.createQuery("select count(p) from Programme p where p.archivedAt is null "
				+ "and p.programmeId like :pattern and exists "
				+ "(select d.posId from Postponement d where d.programmeId = p.programmeId)", Long.class)
				.setParameter("pattern", programmeId + "%").getSingleResult();
		return matching > 0;
	}

	@Override
	@Transactional
	public void deleteProgrammesStartingWith(String programmeId) {
		// A blank identifier must never reach the pattern: it would delete every programme.
		if (programmeId != null && !programmeId.equals("")) {
			execute(em.createQuery("delete from Programme p where p.programmeId like :pattern")
					.setParameter("pattern", programmeId + "%"));
		}
	}

	@Override
	@Transactional(noRollbackFor = EmptyResultDataAccessException.class)
	public String getStudentProgrammeId(String studId) {
		return one(em.createQuery("select distinct p.programmeId from Programme p where p.programmeId in "
				+ "(select r.programmeId from Registration r where r.studentId = :student)", String.class)
				.setParameter("student", studId));
	}

	@Override
	public List<Programme> listProgrammes() {
		return detached(em.createQuery("select p from Programme p where p.archivedAt is null order by p.programmeId",
				Programme.class).getResultList());
	}

	@Override
	public List<Programme> listProgrammes(boolean includeArchived, int offset, int limit) {
		String where = includeArchived ? "" : " where p.archivedAt is null";
		return detached(em.createQuery("select p from Programme p" + where + " order by p.programmeId",
				Programme.class).setFirstResult(offset).setMaxResults(limit).getResultList());
	}

	@Override
	public long countProgrammes(boolean includeArchived) {
		return em.createQuery("select count(p) from Programme p"
				+ (includeArchived ? "" : " where p.archivedAt is null"), Long.class).getSingleResult();
	}

	@Override
	public List<Programme> listArchivedProgrammes() {
		return detached(em.createQuery("select p from Programme p where p.archivedAt is not null "
				+ "order by p.programmeId", Programme.class).getResultList());
	}

	/** Archives or restores every year record of the programme code (the code itself and CODE_Y*). */
	@Override
	@Transactional
	public void setProgrammeArchived(String programmeId, boolean archived) {
		Date stamp = archived ? new Date() : null;
		List<String> ids = em.createQuery("select p.programmeId from Programme p", String.class).getResultList();
		for (String id : ids) {
			if (id.equals(programmeId) || id.startsWith(programmeId + "_Y")) {
				execute(em.createQuery("update Programme p set p.archivedAt = :stamp where p.programmeId = :id")
						.setParameter("stamp", stamp).setParameter("id", id));
			}
		}
	}

	@Override
	public int countRows() {
		return count(em.createQuery("select count(p) from Programme p", Long.class));
	}

	@Override
	@Transactional(noRollbackFor = EmptyResultDataAccessException.class)
	public Programme getProgramme(String progId) {
		List<Programme> programmes = em.createQuery(
				"select p from Programme p where p.programmeId = :id", Programme.class)
				.setParameter("id", progId).setMaxResults(1).getResultList();
		if (programmes.isEmpty()) {
			throw new EmptyResultDataAccessException(1);
		}
		return detached(programmes.get(0));
	}

	@Override
	@Transactional
	public Programme updateProgrammeCoordinator(String coordinatorId, String progId) {
		execute(em.createQuery("update Programme p set p.coordinatorId = :coordinator where p.programmeId = :id")
				.setParameter("coordinator", coordinatorId).setParameter("id", progId));
		return getProgramme(progId);
	}

	@Override
	@Transactional
	public void updateProgramme(String programmeId, int numYears, int progYear, String coordinatorId) {
		execute(em.createQuery("update Programme p set p.numYears = :years, p.progYear = :year, "
				+ "p.coordinatorId = :coordinator where p.programmeId = :id").setParameter("years", numYears)
				.setParameter("year", progYear).setParameter("coordinator", coordinatorId)
				.setParameter("id", programmeId));
	}
}
