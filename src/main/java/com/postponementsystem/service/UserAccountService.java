package com.postponementsystem.service;

import java.util.List;

import com.postponementsystem.domain.UserAccount;
import com.postponementsystem.dto.PagedResult;

/** Administrator-only management of user accounts and their roles. */
public interface UserAccountService {

	List<UserAccount> listUsers();

	PagedResult<UserAccount> listUsers(String search, int page, int pageSize);

	UserAccount getUser(int userId);

	void createUser(String username, String password, boolean enabled, List<String> roles);

	/** A blank password keeps the existing one. */
	void updateUser(int userId, String username, String password, boolean enabled, List<String> roles);

	void deleteUser(int userId);
}
