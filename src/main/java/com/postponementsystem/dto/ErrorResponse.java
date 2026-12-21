package com.postponementsystem.dto;

import java.time.Instant;
import java.util.List;

/** Consistent JSON body of every REST error. */
public record ErrorResponse(Instant timestamp, int status, String error, String message, String path,
		List<FieldError> fieldErrors) {

	/** A validation failure on one request field. */
	public record FieldError(String field, String message) {
	}
}
