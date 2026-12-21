package com.postponementsystem.persistence;

import java.util.Map;

import jakarta.persistence.PersistenceException;

import org.hibernate.HibernateException;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.annotation.PersistenceExceptionTranslationAdvisor;
import org.springframework.dao.annotation.PersistenceExceptionTranslationPostProcessor;
import org.springframework.dao.support.PersistenceExceptionTranslator;
import org.springframework.stereotype.Repository;

/**
 * Translates JPA/Hibernate failures thrown by the {@link Repository} classes into Spring's
 * {@link DataAccessException} hierarchy, like the standard post-processor, but leaves the
 * IllegalArgumentException / IllegalStateException that repositories throw deliberately for invalid
 * requests untouched: the standard translator would turn them into InvalidDataAccessApiUsageException and
 * the callers that handle IllegalArgumentException would no longer see them.
 */
public class RepositoryExceptionTranslationPostProcessor extends PersistenceExceptionTranslationPostProcessor {

	private static final long serialVersionUID = 1L;

	@Override
	public void setBeanFactory(BeanFactory beanFactory) throws BeansException {
		super.setBeanFactory(beanFactory);
		this.advisor = new PersistenceExceptionTranslationAdvisor(
				new PersistenceFailuresOnly((ListableBeanFactory) beanFactory), Repository.class);
	}

	/** Delegates to the JPA persistence exception translators, but only for genuine persistence failures. */
	private static final class PersistenceFailuresOnly implements PersistenceExceptionTranslator {

		private final ListableBeanFactory beanFactory;

		PersistenceFailuresOnly(ListableBeanFactory beanFactory) {
			this.beanFactory = beanFactory;
		}

		@Override
		public DataAccessException translateExceptionIfPossible(RuntimeException ex) {
			if (!(ex instanceof PersistenceException) && !(ex instanceof HibernateException)) {
				return null;
			}
			Map<String, PersistenceExceptionTranslator> translators = BeanFactoryUtils
					.beansOfTypeIncludingAncestors(beanFactory, PersistenceExceptionTranslator.class, false, false);
			for (PersistenceExceptionTranslator translator : translators.values()) {
				if (translator != this) {
					DataAccessException translated = translator.translateExceptionIfPossible(ex);
					if (translated != null) {
						return translated;
					}
				}
			}
			return null;
		}
	}
}
