package com.postponementsystem.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One authority (for example ROLE_ADMIN) granted to a login account: a row of the user_roles table. */
@Entity
@Table(name = "user_roles")
public class UserRole {

	@Id
	@Column(name = "USER_ROLE_ID")
	private int userRoleId;
	@Column(name = "USER_ID", nullable = false)
	private int userId;
	@Column(name = "AUTHORITY", nullable = false)
	private String authority;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "USER_ID", insertable = false, updatable = false)
	private UserAccount account;

	public UserRole() {
		// Required by JPA
	}

	public UserRole(int userRoleId, int userId, String authority) {
		this.userRoleId = userRoleId;
		this.userId = userId;
		this.authority = authority;
	}

	public int getUserRoleId() {
		return userRoleId;
	}

	public int getUserId() {
		return userId;
	}

	public String getAuthority() {
		return authority;
	}

	/** Read-only association to the account holding the authority (lazy). */
	public UserAccount getAccount() {
		return account;
	}
}
