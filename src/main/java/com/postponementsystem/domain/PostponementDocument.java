package com.postponementsystem.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The reference to a postponement's supporting document in Google Drive. It is mapped separately from
 * {@link Postponement} because the Drive_File_ID column exists only in the PostgreSQL (Heroku) schema:
 * the local MySQL schema has no such column, so it must never appear in the postponement queries.
 */
@Entity
@Table(name = "postponements")
public class PostponementDocument {

	@Id
	@Column(name = "Pos_ID")
	private int posId;
	@Column(name = "Drive_File_ID")
	private String driveFileId;

	public int getPosId() {
		return posId;
	}

	public String getDriveFileId() {
		return driveFileId;
	}
}
