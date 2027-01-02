package com.postponementsystem.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.UserAccount;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.repository.UserAccountDAO;

@Service
@Transactional(readOnly = true)
public class UserAccountServiceImpl implements UserAccountService {

	static final List<String> ALLOWED_ROLES = Arrays.asList("ROLE_USER", "ROLE_LECTURER", "ROLE_ADMIN");
	private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_.@-]{2,45}");
	private static final int MIN_PASSWORD_LENGTH = 6;

	@Autowired
	private UserAccountDAO userAccountDAO;
	private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

	private Authentication requireAdministrator() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.isAuthenticated() && authentication.getAuthorities() != null) {
			for (GrantedAuthority granted : authentication.getAuthorities()) {
				if ("ROLE_ADMIN".equals(granted.getAuthority())) {
					return authentication;
				}
			}
		}
		throw new AccessDeniedException("Administrator access is required to manage user accounts.");
	}

	@Override
	public List<UserAccount> listUsers() {
		requireAdministrator();
		return userAccountDAO.listUsers();
	}

	@Override
	public PagedResult<UserAccount> listUsers(String search, int page) {
		requireAdministrator();
		int safePage = Math.max(0, page);
		int safePageSize = PagedResult.PAGE_SIZE;
		long total = userAccountDAO.countUsers(search);
		int totalPages = (int) ((total + safePageSize - 1) / safePageSize);
		safePage = totalPages == 0 ? 0 : Math.min(safePage, totalPages - 1);
		List<UserAccount> accounts = userAccountDAO.listUsers(search, safePage * safePageSize, safePageSize);
		return new PagedResult<UserAccount>(accounts, safePage, safePageSize, total);
	}

	@Override
	public UserAccount getUser(int userId) {
		requireAdministrator();
		return userAccountDAO.getUser(userId);
	}

	private String validUsername(String username) {
		String trimmed = username == null ? "" : username.trim();
		if (!USERNAME.matcher(trimmed).matches()) {
			throw new IllegalArgumentException(
					"The username must be 2-45 characters: letters, digits, '.', '_', '-' or '@'.");
		}
		return trimmed;
	}

	private List<String> validRoles(List<String> roles) {
		List<String> cleaned = new ArrayList<String>();
		if (roles != null) {
			for (String role : roles) {
				if (!ALLOWED_ROLES.contains(role)) {
					throw new IllegalArgumentException("Unknown role: " + role);
				}
				if (!cleaned.contains(role)) {
					cleaned.add(role);
				}
			}
		}
		if (cleaned.isEmpty()) {
			throw new IllegalArgumentException("Select at least one role.");
		}
		return cleaned;
	}

	private void validPassword(String password) {
		if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
			throw new IllegalArgumentException("The password must be at least " + MIN_PASSWORD_LENGTH
					+ " characters.");
		}
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void createUser(String username, String password, boolean enabled, List<String> roles) {
		requireAdministrator();
		userAccountDAO.lockAdministratorChanges();
		String name = validUsername(username);
		validPassword(password);
		List<String> cleanedRoles = validRoles(roles);
		if (userAccountDAO.findByUsername(name) != null) {
			throw new IllegalArgumentException("That username is already in use.");
		}
		try {
			int id = userAccountDAO.createUser(name, passwordEncoder.encode(password), enabled);
			userAccountDAO.replaceRoles(id, cleanedRoles);
		} catch (DuplicateKeyException e) {
			throw new IllegalArgumentException("That username is already in use.");
		}
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateUser(int userId, String username, String password, boolean enabled, List<String> roles) {
		Authentication administrator = requireAdministrator();
		userAccountDAO.lockAdministratorChanges();
		UserAccount existing = userAccountDAO.getUser(userId);
		if (existing == null) {
			throw new IllegalArgumentException("The account does not exist.");
		}
		String name = validUsername(username);
		List<String> cleanedRoles = validRoles(roles);
		UserAccount sameName = userAccountDAO.findByUsername(name);
		if (sameName != null && sameName.getUserId() != userId) {
			throw new IllegalArgumentException("That username is already in use.");
		}
		boolean self = existing.getUsername().equals(administrator.getName());
		if (self && (!enabled || !cleanedRoles.contains("ROLE_ADMIN") || !name.equals(existing.getUsername()))) {
			throw new IllegalArgumentException(
					"You cannot disable, rename or remove the administrator role from your own account.");
		}
		boolean losesAdministration = existing.hasRole("ROLE_ADMIN") && existing.isEnabled()
				&& (!enabled || !cleanedRoles.contains("ROLE_ADMIN"));
		if (losesAdministration && userAccountDAO.countEnabledAdministrators() <= 1) {
			throw new IllegalArgumentException("At least one enabled administrator account must remain.");
		}
		if (password != null && !password.isEmpty()) {
			validPassword(password);
		}
		userAccountDAO.updateUser(userId, name, enabled);
		if (password != null && !password.isEmpty()) {
			userAccountDAO.updatePassword(userId, passwordEncoder.encode(password));
		}
		userAccountDAO.replaceRoles(userId, cleanedRoles);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void deleteUser(int userId) {
		Authentication administrator = requireAdministrator();
		userAccountDAO.lockAdministratorChanges();
		UserAccount existing = userAccountDAO.getUser(userId);
		if (existing == null) {
			throw new IllegalArgumentException("The account does not exist.");
		}
		if (existing.getUsername().equals(administrator.getName())) {
			throw new IllegalArgumentException("You cannot delete your own account.");
		}
		if (existing.hasRole("ROLE_ADMIN") && existing.isEnabled()
				&& userAccountDAO.countEnabledAdministrators() <= 1) {
			throw new IllegalArgumentException("At least one enabled administrator account must remain.");
		}
		userAccountDAO.deleteUser(userId);
	}
}
