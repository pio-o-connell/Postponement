package com.postponementsystem.repository;

import java.util.List;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Semester;

/** JPA/Hibernate implementation of the semester queries. */
@Repository
@Transactional(readOnly = true)
public class SemesterJpaRepository extends AbstractJpaRepository implements SemesterDAO {

	@Override
	public List<Semester> listSemesters() {
		return detached(em.createQuery("select s from Semester s order by s.semesterId", Semester.class)
				.getResultList());
	}
}
