package com.postponementsystem.controllers.rest;

import java.time.Instant;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.persistence.OptimisticLockException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.postponementsystem.dto.ErrorResponse;
import com.postponementsystem.exceptions.AssignmentMissingException;
import com.postponementsystem.exceptions.InvalidPostponementStateException;
import com.postponementsystem.exceptions.RecordInUseException;

/** Turns every failure of the REST controllers into the same JSON error body with a meaningful status. */
@RestControllerAdvice(basePackages = "com.postponementsystem.controllers.rest")
public class RestExceptionHandler {

	private static final Logger logger = LoggerFactory.getLogger(RestExceptionHandler.class);

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ErrorResponse> invalidBody(MethodArgumentNotValidException e, HttpServletRequest request) {
		List<ErrorResponse.FieldError> fields = e.getBindingResult().getFieldErrors().stream()
				.map(f -> new ErrorResponse.FieldError(f.getField(), f.getDefaultMessage())).toList();
		List<ErrorResponse.FieldError> objectErrors = e.getBindingResult().getGlobalErrors().stream()
				.map(g -> new ErrorResponse.FieldError(g.getObjectName(), g.getDefaultMessage())).toList();
		return respond(HttpStatus.BAD_REQUEST, "The request is not valid.", request,
				java.util.stream.Stream.concat(fields.stream(), objectErrors.stream()).toList());
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
			MethodArgumentTypeMismatchException.class })
	public ResponseEntity<ErrorResponse> unreadable(Exception e, HttpServletRequest request) {
		return respond(HttpStatus.BAD_REQUEST, "The request could not be read.", request, null);
	}

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<ErrorResponse> badRequest(IllegalArgumentException e, HttpServletRequest request) {
		return respond(HttpStatus.BAD_REQUEST, e.getMessage(), request, null);
	}

	@ExceptionHandler({ InvalidPostponementStateException.class, AssignmentMissingException.class,
			RecordInUseException.class })
	public ResponseEntity<ErrorResponse> conflict(RuntimeException e, HttpServletRequest request) {
		return respond(HttpStatus.CONFLICT, e.getMessage(), request, null);
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<ErrorResponse> forbidden(AccessDeniedException e, HttpServletRequest request) {
		return respond(HttpStatus.FORBIDDEN, e.getMessage(), request, null);
	}

	@ExceptionHandler(EmptyResultDataAccessException.class)
	public ResponseEntity<ErrorResponse> notFound(EmptyResultDataAccessException e, HttpServletRequest request) {
		return respond(HttpStatus.NOT_FOUND, "The requested record does not exist.", request, null);
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<ErrorResponse> integrity(DataIntegrityViolationException e, HttpServletRequest request) {
		logger.warn("Data integrity violation on {}: {}", request.getRequestURI(), e.getMostSpecificCause().getMessage());
		return respond(HttpStatus.CONFLICT,
				"The change conflicts with existing data (duplicate or referenced record).", request, null);
	}

	@ExceptionHandler({ OptimisticLockException.class, OptimisticLockingFailureException.class })
	public ResponseEntity<ErrorResponse> optimisticConflict(RuntimeException e, HttpServletRequest request) {
		return respond(HttpStatus.CONFLICT,
				"This application has been modified by another user. Please refresh and try again.", request, null);
	}

	@ExceptionHandler(DataAccessException.class)
	public ResponseEntity<ErrorResponse> database(DataAccessException e, HttpServletRequest request) {
		logger.error("Database failure on {}", request.getRequestURI(), e);
		return respond(HttpStatus.INTERNAL_SERVER_ERROR, "The request could not be completed.", request, null);
	}

	private ResponseEntity<ErrorResponse> respond(HttpStatus status, String message, HttpServletRequest request,
			List<ErrorResponse.FieldError> fieldErrors) {
		return ResponseEntity.status(status).contentType(org.springframework.http.MediaType.APPLICATION_JSON)
				.body(new ErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(), message,
						request.getRequestURI(), fieldErrors));
	}
}
