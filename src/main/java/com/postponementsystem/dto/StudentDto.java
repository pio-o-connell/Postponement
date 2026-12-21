package com.postponementsystem.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.postponementsystem.domain.Student;

/** JSON view of a student. */
public record StudentDto(String studentId, String firstName, String lastName, String email, boolean archived) {

	public static StudentDto from(Student s) {
		return new StudentDto(s.getStudentId(), s.getFirstName(), s.getLastName(), s.getEmail(),
				s.getArchivedAt() != null);
	}

	/** Body of POST /api/students and PUT /api/students/{id} (the id in the path wins on update). */
	public record Request(
			@NotBlank(message = "The student id is required")
			@Size(min = 2, max = 12, message = "Student id must be not less than two and not more than 12 characters")
			String studentId,
			@NotBlank(message = "The first name is required")
			@Size(min = 2, max = 20, message = "First name must be not less than two and not more than 20 characters")
			String firstName,
			@NotBlank(message = "The last name is required")
			@Size(min = 2, max = 30, message = "Last name must be not less than two and not more than 30 characters")
			String lastName,
			@Size(min = 8, max = 30, message = "Email address must be not less than eight and not more than 30 characters")
			String email) {
	}
}
