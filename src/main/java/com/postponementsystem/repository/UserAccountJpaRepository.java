package com.postponementsystem.repository;

import java.util.List;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.UserAccount;
import com.postponementsystem.domain.UserRole;

/** JPA/Hibernate implementation of the login account and role persistence operations. */
@Repository
@Transactional(readOnly = true)
public class UserAccountJpaRepository extends AbstractJpaRepository implements UserAccountDAO {

	private UserAccount withRoles(UserAccount account) {
		if (account != null) {
			account.setRoles(em.createQuery("select r.authority from UserRole r where r.userId = :id "
					+ "order by r.userRoleId", String.class).setParameter("id", account.getUserId()).getResultList());
			em.detach(account);
		}
		return account;
	}

	@Override
	public List<UserAccount> listUsers() {
		List<UserAccount> accounts = em.createQuery("select u from UserAccount u order by u.username",
				UserAccount.class).getResultList();
		for (UserAccount account : accounts) {
			withRoles(account);
		}
		return accounts;
	}

	@Override
	public List<UserAccount> listUsers(String search, int offset, int limit) {
		String term = search == null ? "" : search.trim();
		String jpql = "select u from UserAccount u"
				+ (term.isEmpty() ? "" : " where lower(u.username) like :search")
				+ " order by u.username";
		jakarta.persistence.TypedQuery<UserAccount> query = em.createQuery(jpql, UserAccount.class);
		if (!term.isEmpty()) {
			query.setParameter("search", "%" + term.toLowerCase() + "%");
		}
		List<UserAccount> accounts = query.setFirstResult(offset).setMaxResults(limit).getResultList();
		for (UserAccount account : accounts) {
			withRoles(account);
		}
		return accounts;
	}

	@Override
	public long countUsers(String search) {
		String term = search == null ? "" : search.trim();
		String jpql = "select count(u) from UserAccount u"
				+ (term.isEmpty() ? "" : " where lower(u.username) like :search");
		jakarta.persistence.TypedQuery<Long> query = em.createQuery(jpql, Long.class);
		if (!term.isEmpty()) {
			query.setParameter("search", "%" + term.toLowerCase() + "%");
		}
		return query.getSingleResult();
	}

	@Override
	public UserAccount getUser(int userId) {
		return withRoles(em.find(UserAccount.class, userId));
	}

	@Override
	public UserAccount findByUsername(String username) {
		List<UserAccount> found = em.createQuery("select u from UserAccount u where u.username = :name",
				UserAccount.class).setParameter("name", username).getResultList();
		return found.isEmpty() ? null : withRoles(found.get(0));
	}

	@Override
	@Transactional
	public int createUser(String username, String passwordHash, boolean enabled) {
		int id = em.createQuery("select coalesce(max(u.userId), 0) + 1 from UserAccount u", Integer.class)
				.getSingleResult();
		UserAccount account = new UserAccount();
		account.setUserId(id);
		account.setUsername(username);
		account.setPasswordHash(passwordHash);
		account.setEnabled(enabled);
		insert(account);
		return id;
	}

	@Override
	@Transactional
	public int updateUser(int userId, String username, boolean enabled) {
		return execute(em.createQuery("update UserAccount u set u.username = :name, u.enabled = :enabled "
				+ "where u.userId = :id").setParameter("name", username).setParameter("enabled", enabled)
				.setParameter("id", userId));
	}

	@Override
	@Transactional
	public int updatePassword(int userId, String passwordHash) {
		return execute(em.createQuery("update UserAccount u set u.passwordHash = :hash where u.userId = :id")
				.setParameter("hash", passwordHash).setParameter("id", userId));
	}

	@Override
	@Transactional
	public int deleteUser(int userId) {
		execute(em.createQuery("delete from UserRole r where r.userId = :id").setParameter("id", userId));
		return execute(em.createQuery("delete from UserAccount u where u.userId = :id").setParameter("id", userId));
	}

	@Override
	@Transactional
	public void replaceRoles(int userId, List<String> roles) {
		execute(em.createQuery("delete from UserRole r where r.userId = :id").setParameter("id", userId));
		for (String role : roles) {
			int id = em.createQuery("select coalesce(max(r.userRoleId), -1) + 1 from UserRole r", Integer.class)
					.getSingleResult();
			insert(new UserRole(id, userId, role));
		}
	}

	@Override
	@Transactional
	public void lockAdministratorChanges() {
		int updated = em.createNativeQuery("update administrator_change_guard set revision = not revision "
				+ "where guard_id = 1").executeUpdate();
		if (updated != 1) {
			throw new IllegalStateException("Administrator change guard is missing; apply the database migration.");
		}
	}

	@Override
	public int countEnabledAdministrators() {
		return em.createQuery("select u from UserAccount u where u.enabled = true "
				+ "and exists (select r.userRoleId from UserRole r where r.userId = u.userId "
				+ "and r.authority = 'ROLE_ADMIN') order by u.userId", UserAccount.class)
				.setLockMode(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE).getResultList().size();
	}
}
