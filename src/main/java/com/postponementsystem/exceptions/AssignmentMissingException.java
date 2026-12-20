package com.postponementsystem.exceptions;

/**
 * Thrown when a postponement cannot be routed because the programme or module has no assigned lecturer.
 * An administrator must configure the assignment before the application can be submitted.
 */
public class AssignmentMissingException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public AssignmentMissingException(String message) {
		super(message);
	}
}
