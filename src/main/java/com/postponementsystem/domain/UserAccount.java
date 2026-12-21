package com.postponementsystem.domain;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/**
 * A login account and its authorities (roles). The password hash is write-only: it is mapped to the
 * database but has no getter, so it is never exposed to views or JSON. Roles live in the user_roles
 * table (see {@link UserRole}) and are loaded by the repository.
 */
@Entity
@Table(name = "users")
public class UserAccount {

	@Id
	@Column(name = "USER_ID")
	private int userId;
	@Column(name = "USERNAME", nullable = false)
	private String username;
	@Column(name = "PASSWORD", nullable = false)
	@SuppressWarnings("unused")
	private String passwordHash;
	@Column(name = "ENABLED", nullable = false)
	private boolean enabled;
	@Transient
	private List<String> roles = new ArrayList<String>();

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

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
