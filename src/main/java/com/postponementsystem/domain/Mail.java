package com.postponementsystem.domain;


import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import com.postponementsystem.service.MailService;


@Component
public class Mail implements MailService {

	@Autowired
	private JavaMailSender mailSender;	

	@Value("${SMTP_FROM:${smtp.from:}}")
	private String fromAddress;

	@Value("${SMTP_ADMISSIONS_TO:${smtp.admissions.to:}}")
	private String admissionsAddress;

	@Value("${SMTP_TEST_MODE:${mail.test-mode:false}}")
	private boolean testMode;

	@Value("${SMTP_TEST_RECIPIENT:${mail.test-recipient:}}")
	private String testRecipient;
	
	public void sendProgrammePostponementMail(String studentName, String studentId, String programmeId) { 
		
		SimpleMailMessage message = createMessage();
		message.setSubject("Request Programme Postponement");
		message.setText("A request for a programme postponement has been submitted.\n\n" + 
		"Student Name: " + studentName + "\nStudent ID: " + studentId +"\nProgramme ID: " + programmeId);
		mailSender.send(message);	
	}

	@Override
	public void sendModulePostponementMail(String studentName, String studentId, String moduleId, int crnNumber) {
		SimpleMailMessage message = createMessage();
		message.setSubject("Request Module Postponement");
		message.setText("A request for a module postponement has been submitted.\n\n" + 
		"Student Name: " + studentName + "\nStudent ID: " + studentId +"\nModule ID: " + moduleId + "\nCRN: " + crnNumber );
		mailSender.send(message);
		
	}

	@Override
	public void sendLecturerNotificationMail(LecturerNotification notification) {
		Lecturer lecturer = notification.getLecturer();
		String email = lecturer.getEmail();
		if (email == null || email.trim().isEmpty()) {
			throw new MailPreparationException("Lecturer email address is not configured for " + lecturer.getLectId());
		}
		boolean programme = "PROGRAMME".equals(notification.getApplicationType());
		String submitted = notification.getSubmittedAt() == null ? "today"
				: new java.text.SimpleDateFormat("dd MMM yyyy HH:mm").format(notification.getSubmittedAt());
		SimpleMailMessage message = createMessage(testMode ? null : email.trim());
		message.setSubject("New " + (programme ? "programme" : "module") + " postponement application for your review");
		message.setText("Dear " + lecturer.getFirstName() + " " + lecturer.getLastName() + ",\n\n"
				+ "A postponement application including " + (notification.getModuleNames().size() == 1
						? "a module" : "modules") + " you are assigned to has been submitted.\n\n"
				+ "Student: " + notification.getStudentName() + " (" + notification.getStudentId() + ")\n"
				+ "Postponement type: " + (programme ? "Programme postponement" : "Module postponement") + "\n"
				+ "Programme: " + notification.getProgrammeId() + "\n"
				+ "Your module" + (notification.getModuleNames().size() == 1 ? "" : "s") + ": "
				+ String.join(", ", notification.getModuleNames()) + "\n"
				+ "Submitted: " + submitted + "\n\n"
				+ "Please sign in to the Postponement system to review it.");
		mailSender.send(message);
	}

	private SimpleMailMessage createMessage() {
		return createMessage(null);
	}

	/** A null recipient means the admissions address; in test mode every message goes to the test recipient. */
	private SimpleMailMessage createMessage(String lecturerRecipient) {
		if (fromAddress == null || fromAddress.trim().isEmpty()) {
			throw new MailPreparationException("SMTP sender address is not configured.");
		}
		String recipient = testMode ? testRecipient : (lecturerRecipient != null ? lecturerRecipient : admissionsAddress);
		if (recipient == null || recipient.trim().isEmpty()) {
			throw new MailPreparationException(testMode
					? "SMTP test recipient is not configured."
					: "SMTP admissions recipient is not configured.");
		}
		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(fromAddress.trim());
		message.setTo(recipient.trim());
		return message;
	}
}

