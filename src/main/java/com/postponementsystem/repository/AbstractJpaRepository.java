package com.postponementsystem.repository;

import java.util.Date;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;

/**
 * Shared EntityManager helpers for the JPA repositories.
 *
 * <p>Entities are handed to the service and view layers as plain objects, so everything read here is detached
 * from the persistence context. Bulk statements (conditional updates and deletes) run as single JPQL
 * statements, which keeps their atomic "update where the state is still X" semantics; the persistence context
 * is flushed before and cleared after them so later reads in the same transaction never see stale rows.
 */
abstract class AbstractJpaRepository {

	@PersistenceContext
	protected EntityManager em;

	protected static Date now() {
		return new Date();
	}

	/** Runs a bulk update/delete and returns the number of affected rows. */
	protected int execute(Query query) {
		em.flush();
		int affected = query.executeUpdate();
		em.clear();
		return affected;
	}

	/** Persists a new entity and flushes so constraint violations surface from the repository call. */
	protected <T> T insert(T entity) {
		em.persist(entity);
		em.flush();
		return entity;
	}

	protected <T> T detached(T entity) {
		if (entity != null) {
			em.detach(entity);
		}
		return entity;
	}

	protected <T> List<T> detached(List<T> entities) {
		for (T entity : entities) {
			em.detach(entity);
		}
		return entities;
	}

	/** Mirrors JdbcTemplate.queryForObject: exactly one row is expected (the row may carry a null value). */
	protected <T> T one(TypedQuery<T> query) {
		List<T> found = query.setMaxResults(2).getResultList();
		if (found.isEmpty()) {
			throw new EmptyResultDataAccessException(1);
		}
		if (found.size() > 1) {
			throw new IncorrectResultSizeDataAccessException(1, found.size());
		}
		return found.get(0);
	}

	protected int count(TypedQuery<Long> query) {
		return query.getSingleResult().intValue();
	}

	protected static String name(String first, String last) {
		if (first == null && last == null) {
			return null;
		}
		return ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
	}
}
