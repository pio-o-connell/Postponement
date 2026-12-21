package com.postponementsystem.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.postponementsystem.domain.Lecturer;

/** JSON view of a lecturer. */
public record LecturerDto(String lecturerId, String firstName, String lastName, String email, boolean archived) {

	public static LecturerDto from(Lecturer l) {
		return new LecturerDto(l.getLectId(), l.getFirstName(), l.getLastName(), l.getEmail(),
				l.getArchivedAt() != null);
	}

	/** Body of POST /api/lecturers and PUT /api/lecturers/{id} (the id in the path wins on update). */
	public record Request(
			@NotBlank(message = "The lecturer id is required")
			@Size(min = 2, max = 4, message = "Lecturer id must be not less than two and not more than four characters")
			String lecturerId,
			@NotBlank(message = "The first name is required")
			@Size(min = 2, max = 20, message = "First name must be not less than two and not more than 20 characters")
			String firstName,
			@NotBlank(message = "The last name is required")
			@Size(min = 2, max = 30, message = "Last name must be not less than two and not more than 30 characters")
			String lastName,
			@NotBlank(message = "The email address is required")
			@Size(min = 8, max = 30, message = "Email address must be not less than eight and not more than 30 characters")
			String email) {
	}
}
