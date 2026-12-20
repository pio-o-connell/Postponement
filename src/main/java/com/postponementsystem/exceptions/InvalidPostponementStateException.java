package com.postponementsystem.exceptions;

public class InvalidPostponementStateException extends RuntimeException {
	private static final long serialVersionUID = 1L;

	public InvalidPostponementStateException(String message) {
		super(message);
	}
}
