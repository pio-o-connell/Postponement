package com.postponementsystem.repository;

import java.util.List;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.support.JdbcDaoSupport;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.UserAccount;

@Repository
public class UserAccountJdbcDaoSupport extends JdbcDaoSupport implements UserAccountDAO {

	@Autowired
	UserAccountJdbcDaoSupport(DataSource dataSource) {
		setDataSource(dataSource);
	}

	private UserAccount mapUser(java.sql.ResultSet rs) throws java.sql.SQLException {
		UserAccount account = new UserAccount();
		account.setUserId(rs.getInt("USER_ID"));
		account.setUsername(rs.getString("USERNAME"));
		account.setEnabled(rs.getBoolean("ENABLED"));
		return account;
	}

	private void loadRoles(UserAccount account) {
		account.setRoles(getJdbcTemplate().queryForList(
				"select AUTHORITY from user_roles where USER_ID = ? order by USER_ROLE_ID",
				String.class, account.getUserId()));
	}

	@Override
	public List<UserAccount> listUsers() {
		List<UserAccount> accounts = getJdbcTemplate().query(
				"select USER_ID, USERNAME, ENABLED from users order by USERNAME",
				(rs, rowNumber) -> mapUser(rs));
		for (UserAccount account : accounts) {
			loadRoles(account);
		}
		return accounts;
	}

	@Override
	public UserAccount getUser(int userId) {
		List<UserAccount> found = getJdbcTemplate().query(
				"select USER_ID, USERNAME, ENABLED from users where USER_ID = ?",
				(rs, rowNumber) -> mapUser(rs), userId);
		if (found.isEmpty()) {
			return null;
		}
		loadRoles(found.get(0));
		return found.get(0);
	}

	@Override
	public UserAccount findByUsername(String username) {
		List<UserAccount> found = getJdbcTemplate().query(
				"select USER_ID, USERNAME, ENABLED from users where USERNAME = ?",
				(rs, rowNumber) -> mapUser(rs), username);
		if (found.isEmpty()) {
			return null;
		}
		loadRoles(found.get(0));
		return found.get(0);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int createUser(String username, String passwordHash, boolean enabled) {
		int id = getJdbcTemplate().queryForObject("select coalesce(max(USER_ID), 0) + 1 from users", Integer.class);
		getJdbcTemplate().update("insert into users (USER_ID, USERNAME, PASSWORD, ENABLED) values (?, ?, ?, ?)",
				id, username, passwordHash, enabled);
		return id;
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int updateUser(int userId, String username, boolean enabled) {
		return getJdbcTemplate().update("update users set USERNAME = ?, ENABLED = ? where USER_ID = ?",
				username, enabled, userId);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int updatePassword(int userId, String passwordHash) {
		return getJdbcTemplate().update("update users set PASSWORD = ? where USER_ID = ?", passwordHash, userId);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int deleteUser(int userId) {
		getJdbcTemplate().update("delete from user_roles where USER_ID = ?", userId);
		return getJdbcTemplate().update("delete from users where USER_ID = ?", userId);
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void replaceRoles(int userId, List<String> roles) {
		getJdbcTemplate().update("delete from user_roles where USER_ID = ?", userId);
		for (String role : roles) {
			int id = getJdbcTemplate().queryForObject("select coalesce(max(USER_ROLE_ID), -1) + 1 from user_roles",
					Integer.class);
			getJdbcTemplate().update("insert into user_roles (USER_ROLE_ID, USER_ID, AUTHORITY) values (?, ?, ?)",
					id, userId, role);
		}
	}

	@Override
	public int countEnabledAdministrators() {
		return getJdbcTemplate().queryForObject("select count(distinct u.USER_ID) from users u "
				+ "join user_roles r on r.USER_ID = u.USER_ID where r.AUTHORITY = 'ROLE_ADMIN' and u.ENABLED = ?",
				Integer.class, true);
	}
}
