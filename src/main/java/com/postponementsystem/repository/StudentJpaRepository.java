package com.postponementsystem.repository;

import java.util.Date;
import java.util.List;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Student;

/** JPA/Hibernate implementation of the student persistence operations (EntityManager based). */
@Repository
@Transactional(readOnly = true)
public class StudentJpaRepository extends AbstractJpaRepository implements StudentDAO {

	@Override
	@Transactional
	public void createStudent(String studId, String firstName, String lastName, String email) {
		insert(new Student(studId, firstName, lastName, email));
	}

	@Override
	@Transactional
	public void deleteStudent(String studId) {
		execute(em.createQuery("delete from AcademicRegistration r where r.enrollmentId in "
				+ "(select e.enrollmentId from ProgrammeEnrollment e where e.studentId = :id)")
				.setParameter("id", studId));
		execute(em.createQuery("delete from ProgrammeEnrollment e where e.studentId = :id").setParameter("id", studId));
		execute(em.createQuery("delete from Student s where s.studentId = :id").setParameter("id", studId));
	}

	@Override
	@Transactional
	public void createMultipleStudents(final List<Student> students) {
		for (Student student : students) {
			em.persist(new Student(student.getStudentId(), student.getFirstName(), student.getLastName(),
					student.getEmail()));
		}
		em.flush();
	}

	@Override
	@Transactional(noRollbackFor = EmptyResultDataAccessException.class)
	public Student getStudent(String id) {
		Student student = em.find(Student.class, id);
		if (student == null) {
			throw new EmptyResultDataAccessException(1);
		}
		return detached(student);
	}

	@Override
	public List<Student> listStudents() {
		return detached(em.createQuery("select s from Student s where s.archivedAt is null order by s.studentId",
				Student.class).getResultList());
	}

	@Override
	public List<Student> listStudents(boolean includeArchived, int offset, int limit) {
		String where = includeArchived ? "" : " where s.archivedAt is null";
		return detached(em.createQuery("select s from Student s" + where + " order by s.studentId",
				Student.class).setFirstResult(offset).setMaxResults(limit).getResultList());
	}

	@Override
	public long countStudents(boolean includeArchived) {
		return em.createQuery("select count(s) from Student s"
				+ (includeArchived ? "" : " where s.archivedAt is null"), Long.class).getSingleResult();
	}

	@Override
	public List<Student> listArchivedStudents() {
		return detached(em.createQuery("select s from Student s where s.archivedAt is not null order by s.studentId",
				Student.class).getResultList());
	}

	@Override
	@Transactional
	public void setStudentArchived(String studId, boolean archived) {
		execute(em.createQuery("update Student s set s.archivedAt = :stamp where s.studentId = :id")
				.setParameter("stamp", archived ? new Date() : null).setParameter("id", studId));
	}

	@Override
	public int countRows() {
		return count(em.createQuery("select count(s) from Student s", Long.class));
	}

	@Override
	@Transactional
	public void updateStudent(String id, String firstname, String lastname, String email) {
		execute(em.createQuery("update Student s set s.firstName = :first, s.lastName = :last, s.email = :email "
				+ "where s.studentId = :id").setParameter("first", firstname).setParameter("last", lastname)
				.setParameter("email", email).setParameter("id", id));
	}

	@Override
	@Transactional
	public void updateStudent(String id, String lastname) {
		execute(em.createQuery("update Student s set s.lastName = :last where s.studentId = :id")
				.setParameter("last", lastname).setParameter("id", id));
	}

	@Override
	@Transactional
	public void updateStudentEmail(String id, String email) {
		execute(em.createQuery("update Student s set s.email = :email where s.studentId = :id")
				.setParameter("email", email).setParameter("id", id));
	}

	@Override
	@Transactional
	public void deleteMultipleStudents(final List<Student> students) {
		for (Student student : students) {
			deleteStudent(student.getStudentId());
		}
	}
}
