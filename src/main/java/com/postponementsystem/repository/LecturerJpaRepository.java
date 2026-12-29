package com.postponementsystem.repository;

import java.util.Date;
import java.util.List;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Lecturer;

/** JPA/Hibernate implementation of the lecturer persistence operations (EntityManager based). */
@Repository
@Transactional(readOnly = true)
public class LecturerJpaRepository extends AbstractJpaRepository implements LecturerDAO {

	@Override
	@Transactional
	public void createLecturer(String lectId, String firstName, String lastName, String email) {
		insert(new Lecturer(lectId, firstName, lastName, email));
	}

	@Override
	@Transactional
	public void deleteLecturer(String lectId) {
		execute(em.createQuery("delete from Lecturer l where l.lectId = :id").setParameter("id", lectId));
	}

	@Override
	@Transactional
	public void createMultipleLecturers(final List<Lecturer> lecturers) {
		for (Lecturer lecturer : lecturers) {
			em.persist(new Lecturer(lecturer.getLectId(), lecturer.getFirstName(), lecturer.getLastName(),
					lecturer.getEmail()));
		}
		em.flush();
	}

	@Override
	@Transactional(noRollbackFor = EmptyResultDataAccessException.class)
	public Lecturer getLecturer(String id) {
		Lecturer lecturer = em.find(Lecturer.class, id);
		if (lecturer == null) {
			throw new EmptyResultDataAccessException(1);
		}
		return detached(lecturer);
	}

	@Override
	public List<Lecturer> listLecturers() {
		return detached(em.createQuery("select l from Lecturer l where l.archivedAt is null order by l.lectId",
				Lecturer.class).getResultList());
	}

	@Override
	public List<Lecturer> listLecturers(boolean includeArchived, int offset, int limit) {
		String where = includeArchived ? "" : " where l.archivedAt is null";
		return detached(em.createQuery("select l from Lecturer l" + where + " order by l.lectId",
				Lecturer.class).setFirstResult(offset).setMaxResults(limit).getResultList());
	}

	@Override
	public long countLecturers(boolean includeArchived) {
		return em.createQuery("select count(l) from Lecturer l"
				+ (includeArchived ? "" : " where l.archivedAt is null"), Long.class).getSingleResult();
	}

	@Override
	public List<Lecturer> listArchivedLecturers() {
		return detached(em.createQuery("select l from Lecturer l where l.archivedAt is not null order by l.lectId",
				Lecturer.class).getResultList());
	}

	/** Archiving a lecturer also releases the modules and programmes they were assigned to. */
	@Override
	@Transactional
	public void setLecturerArchived(String lectId, boolean archived) {
		execute(em.createQuery("update Lecturer l set l.archivedAt = :stamp where l.lectId = :id")
				.setParameter("stamp", archived ? new Date() : null).setParameter("id", lectId));
		if (archived) {
			execute(em.createQuery("update AcademicOffering o set o.lecturerId = null where o.lecturerId = :id")
					.setParameter("id", lectId));
			execute(em.createQuery("update AcademicProgramme p set p.coordinatorId = null where p.coordinatorId = :id")
					.setParameter("id", lectId));
		}
	}

	@Override
	public int countRows() {
		return count(em.createQuery("select count(l) from Lecturer l", Long.class));
	}

	@Override
	@Transactional
	public void updateLecturer(String id, String firstname, String lastname, String email) {
		execute(em.createQuery("update Lecturer l set l.firstName = :first, l.lastName = :last, l.email = :email "
				+ "where l.lectId = :id").setParameter("first", firstname).setParameter("last", lastname)
				.setParameter("email", email).setParameter("id", id));
	}

	@Override
	@Transactional
	public void updateLecturer(String id, String lastname) {
		execute(em.createQuery("update Lecturer l set l.lastName = :last where l.lectId = :id")
				.setParameter("last", lastname).setParameter("id", id));
	}

	@Override
	@Transactional
	public void deleteMultipleLecturers(final List<Lecturer> lecturers) {
		for (Lecturer lecturer : lecturers) {
			deleteLecturer(lecturer.getLectId());
		}
	}
}
