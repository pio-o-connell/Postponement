package com.postponementsystem.repository;

import java.util.List;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Registration;

/** JPA/Hibernate implementation of the registration queries. */
@Repository
@Transactional(readOnly = true)
public class RegistrationJpaRepository extends AbstractJpaRepository implements RegistrationDAO {

	@Override
	public List<Registration> listRegistrations() {
		return detached(em.createQuery("select r from Registration r order by r.studentId, r.crnNumber",
				Registration.class).getResultList());
	}

	@Override
	public int countRows() {
		return count(em.createQuery("select count(r) from Registration r", Long.class));
	}
}
