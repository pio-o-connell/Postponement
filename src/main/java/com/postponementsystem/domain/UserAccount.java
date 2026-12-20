package com.postponementsystem.domain;

import java.util.ArrayList;
import java.util.List;

/** A login account and its authorities (roles). The password hash is never exposed. */
public class UserAccount {

	private int userId;
	private String username;
	private boolean enabled;
	private List<String> roles = new ArrayList<String>();

	public int getUserId() {
		return userId;
	}

	public void setUserId(int userId) {
		this.userId = userId;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public List<String> getRoles() {
		return roles;
	}

	public void setRoles(List<String> roles) {
		this.roles = roles;
	}

	public boolean hasRole(String role) {
		return roles.contains(role);
	}

	/** Comma separated authorities, used to pre-populate the role checkboxes of the Edit popup. */
	public String getRolesCsv() {
		return String.join(",", roles);
	}

	/** Display role using the priority Administrator, Lecturer, Student. */
	public String getRoleLabel() {
		if (roles.contains("ROLE_ADMIN")) {
			return "Administrator";
		}
		if (roles.contains("ROLE_LECTURER")) {
			return "Lecturer";
		}
		if (roles.contains("ROLE_USER")) {
			return "Student";
		}
		return "No role";
	}
}
