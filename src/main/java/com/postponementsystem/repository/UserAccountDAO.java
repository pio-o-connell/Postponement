package com.postponementsystem.repository;

import java.util.List;

import com.postponementsystem.domain.UserAccount;

public interface UserAccountDAO {

	List<UserAccount> listUsers();

	List<UserAccount> listUsers(String search, int offset, int limit);

	long countUsers(String search);

	UserAccount getUser(int userId);

	UserAccount findByUsername(String username);

	int createUser(String username, String passwordHash, boolean enabled);

	int updateUser(int userId, String username, boolean enabled);

	int updatePassword(int userId, String passwordHash);

	int deleteUser(int userId);

	void replaceRoles(int userId, List<String> roles);

	/** Serialize account changes until the enclosing transaction commits. */
	void lockAdministratorChanges();

	/** Number of enabled accounts that hold ROLE_ADMIN. */
	int countEnabledAdministrators();
}
