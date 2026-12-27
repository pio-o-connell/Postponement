package com.postponementsystem.repository;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import jakarta.persistence.LockModeType;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Module;
import com.postponementsystem.domain.Programme;
import com.postponementsystem.domain.Registration;
import com.postponementsystem.domain.Semester;
import com.postponementsystem.domain.Student;

/** JPA/Hibernate implementation of the module persistence operations (EntityManager based). */
@Repository
@Transactional(readOnly = true)
public class ModuleJpaRepository extends AbstractJpaRepository implements ModuleDAO {

	@Override
	@Transactional
	public void createModule(String moduleId, int crnNumber, String name, String lectId, String semesterId) {
		insert(new Module(moduleId, crnNumber, name, lectId, semesterId));
	}

	@Override
	@Transactional
	public void deleteModule(String moduleId, int crnNumber) {
		execute(em.createQuery("delete from ModuleOffering m where m.moduleId = :id and m.crnNumber = :crn")
				.setParameter("id", moduleId).setParameter("crn", crnNumber));
	}

	@Override
	@Transactional
	public void createMultipleModules(final List<Module> modules) {
		for (Module module : modules) {
			em.persist(new Module(module.getModuleId(), module.getCrnNumber(), module.getName(), module.getLectId(),
					module.getSemesterId()));
		}
		em.flush();
	}

	@Override
	@Transactional(noRollbackFor = EmptyResultDataAccessException.class)
	public Module getModule(String moduleId, int crnNumber) {
		Module module = em.find(Module.class, new Module.Key(moduleId, crnNumber));
		if (module == null) {
			throw new EmptyResultDataAccessException(1);
		}
		return detached(module);
	}

	@Override
	@Transactional(noRollbackFor = EmptyResultDataAccessException.class)
	public Module getModuleByName(String name, int crnNumber) {
		return detached(one(em.createQuery("select m from ModuleOffering m where m.name = :name and m.crnNumber = :crn",
				Module.class).setParameter("name", name).setParameter("crn", crnNumber)));
	}

	@Override
	public List<Module> listStudentModules(String studId) {
		return detached(em.createQuery("select m from ModuleOffering m, Registration r, Semester s "
				+ "where r.studentId = :student and m.crnNumber = r.crnNumber "
				+ "and m.semesterId = s.semesterId and s.programmeId = r.programmeId "
				+ "and m.archivedAt is null order by m.name", Module.class)
				.setParameter("student", studId).getResultList());
	}

	@Override
	public List<Registration> listStudentRegistrations(String studId) {
		return detached(em.createQuery("select r from Registration r where r.studentId = :student "
				+ "order by r.programmeId, r.crnNumber", Registration.class)
				.setParameter("student", studId).getResultList());
	}

	@Override
	public List<Registration> listStudentRegistrationsForStudents(List<String> studentIds) {
		if (studentIds.isEmpty()) {
			return List.of();
		}
		return detached(em.createQuery("select r from Registration r where r.studentId in :students "
				+ "order by r.studentId, r.programmeId, r.crnNumber", Registration.class)
				.setParameter("students", studentIds).getResultList());
	}

	@Override
	public List<Module> listActiveModulesByProgramme(String programmeId) {
		return detached(em.createQuery("select m from ModuleOffering m, Semester s, Programme p "
				+ "where m.semesterId = s.semesterId and s.programmeId = p.programmeId "
				+ "and p.programmeId = :programme and p.archivedAt is null and m.archivedAt is null "
				+ "order by m.moduleId, m.crnNumber", Module.class)
				.setParameter("programme", programmeId).getResultList());
	}

	@Override
	@Transactional
	public void replaceStudentRegistrations(String studId, String programmeId, List<Integer> crns,
			boolean confirmed) {
		if (studId == null || studId.isBlank()
				|| em.find(Student.class, studId, LockModeType.PESSIMISTIC_WRITE) == null) {
			throw new IllegalArgumentException("The selected student does not exist.");
		}
		if (programmeId == null || programmeId.isBlank()) {
			throw new IllegalArgumentException("Select a programme.");
		}
		Programme programme = em.find(Programme.class, programmeId, LockModeType.PESSIMISTIC_WRITE);
		if (programme == null || programme.getArchivedAt() != null) {
			throw new IllegalArgumentException("Select an available programme.");
		}
		if (crns == null || crns.isEmpty()) {
			throw new IllegalArgumentException("Select at least one module to establish the student's programme.");
		}
		if (crns.stream().anyMatch(Objects::isNull) || new HashSet<>(crns).size() != crns.size()) {
			throw new IllegalArgumentException("Select each module only once.");
		}
		long existing = em.createQuery("select count(r) from Registration r where r.studentId = :student", Long.class)
				.setParameter("student", studId).getSingleResult();
		if (existing > 0 && !confirmed) {
			throw new IllegalArgumentException("Confirm that the existing registrations will be replaced.");
		}

		for (Integer crn : crns.stream().sorted().toList()) {
			List<Module> modules = em.createQuery("select m from ModuleOffering m where m.crnNumber = :crn",
					Module.class).setParameter("crn", crn).setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
			if (modules.size() != 1 || modules.get(0).getArchivedAt() != null) {
				throw new IllegalArgumentException("Every selected module must be active and belong to the selected programme.");
			}
			Semester semester = em.find(Semester.class, modules.get(0).getSemesterId(),
					LockModeType.PESSIMISTIC_WRITE);
			if (semester == null || !programmeId.equals(semester.getProgrammeId())) {
				throw new IllegalArgumentException("Every selected module must be active and belong to the selected programme.");
			}
		}

		execute(em.createQuery("delete from Registration r where r.studentId = :student").setParameter("student", studId));
		for (Integer crn : crns) {
			em.persist(new Registration(studId, crn, programmeId));
		}
		em.flush();
	}

	@Override
	public List<Module> listModules() {
		return detached(em.createQuery("select m from ModuleOffering m where m.archivedAt is null "
				+ "order by m.moduleId, m.crnNumber", Module.class).getResultList());
	}

	@Override
	public List<Module> listModules(boolean includeArchived, int offset, int limit) {
		String where = includeArchived ? "" : " where m.archivedAt is null";
		return detached(em.createQuery("select m from ModuleOffering m" + where
				+ " order by m.moduleId, m.crnNumber", Module.class)
				.setFirstResult(offset).setMaxResults(limit).getResultList());
	}

	@Override
	public long countModules(boolean includeArchived) {
		return em.createQuery("select count(m) from ModuleOffering m"
				+ (includeArchived ? "" : " where m.archivedAt is null"), Long.class).getSingleResult();
	}

	@Override
	public List<Module> listArchivedModules() {
		return detached(em.createQuery("select m from ModuleOffering m where m.archivedAt is not null "
				+ "order by m.moduleId, m.crnNumber", Module.class).getResultList());
	}

	@Override
	@Transactional
	public void setModuleArchived(String moduleId, int crnNumber, boolean archived) {
		execute(em.createQuery("update ModuleOffering m set m.archivedAt = :stamp "
				+ "where m.moduleId = :id and m.crnNumber = :crn")
				.setParameter("stamp", archived ? new Date() : null).setParameter("id", moduleId)
				.setParameter("crn", crnNumber));
	}

	/** The registration takes the programme from the semester of the module being registered. */
	@Override
	@Transactional
	public void registerStudentForModule(String studId, int crnNumber) {
		Module module = one(em.createQuery("select m from ModuleOffering m where m.crnNumber = :crn", Module.class)
				.setParameter("crn", crnNumber));
		Semester semester = em.find(Semester.class, module.getSemesterId());
		if (semester == null) {
			throw new EmptyResultDataAccessException(1);
		}
		insert(new Registration(studId, crnNumber, semester.getProgrammeId()));
	}

	@Override
	public int countRows() {
		return count(em.createQuery("select count(m) from ModuleOffering m", Long.class));
	}

	@Override
	@Transactional
	public void updateModuleName(String id, int crn, String name) {
		execute(em.createQuery("update ModuleOffering m set m.name = :name where m.moduleId = :id and m.crnNumber = :crn")
				.setParameter("name", name).setParameter("id", id).setParameter("crn", crn));
	}

	@Override
	@Transactional
	public void updateModule(String moduleId, int crnNumber, String name, String lectId, String semesterId) {
		execute(em.createQuery("update ModuleOffering m set m.name = :name, m.lectId = :lect, m.semesterId = :semester "
				+ "where m.moduleId = :id and m.crnNumber = :crn").setParameter("name", name)
				.setParameter("lect", lectId).setParameter("semester", semesterId).setParameter("id", moduleId)
				.setParameter("crn", crnNumber));
	}

	@Override
	@Transactional(noRollbackFor = EmptyResultDataAccessException.class)
	public Module getModuleByCrn(int crnNumber) {
		return detached(one(em.createQuery("select m from ModuleOffering m where m.crnNumber = :crn", Module.class)
				.setParameter("crn", crnNumber)));
	}

	@Override
	public List<Module> listModulesByLecturer(String lectId) {
		return detached(em.createQuery("select m from ModuleOffering m where m.lectId = :lect order by m.crnNumber",
				Module.class).setParameter("lect", lectId).getResultList());
	}

	@Override
	public List<Module> listModulesById(String moduleId) {
		return detached(em.createQuery("select m from ModuleOffering m where m.moduleId = :id order by m.crnNumber",
				Module.class).setParameter("id", moduleId).getResultList());
	}

	@Override
	public List<Module> listModulesByStudentId(String studId) {
		return detached(em.createQuery("select m from ModuleOffering m where m.crnNumber in "
				+ "(select r.crnNumber from Registration r where r.studentId = :student) "
				+ "order by m.moduleId, m.crnNumber", Module.class).setParameter("student", studId).getResultList());
	}
}
