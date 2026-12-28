package com.postponementsystem.domain;

import static org.junit.Assert.assertEquals;

import java.io.InputStream;

import jakarta.mail.internet.MimeMessage;

import org.junit.Test;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

public class MailTest {

	private static final String TEST_RECIPIENT = "connuineill@gmail.com";

	@Test
	public void testModeRoutesModuleNotificationToConfiguredTestRecipient() {
		RecordingJavaMailSender sender = new RecordingJavaMailSender();
		Mail mail = configuredMail(sender, true);

		mail.sendModulePostponementMail("Test Student", "TEST-001", "COMP1000", 12345);

		assertEquals(TEST_RECIPIENT, sender.message.getTo()[0]);
		assertEquals("test-sender@example.invalid", sender.message.getFrom());
		assertEquals("Request Module Postponement", sender.message.getSubject());
		org.junit.Assert.assertTrue(sender.message.getText().contains("Student Name: Test Student"));
		org.junit.Assert.assertTrue(sender.message.getText().contains("Student ID: TEST-001"));
		org.junit.Assert.assertTrue(sender.message.getText().contains("Module ID: COMP1000"));
		org.junit.Assert.assertTrue(sender.message.getText().contains("CRN: 12345"));
	}

	@Test
	public void productionModeUsesAdmissionsRecipient() {
		RecordingJavaMailSender sender = new RecordingJavaMailSender();
		Mail mail = configuredMail(sender, false);

		mail.sendProgrammePostponementMail("Test Student", "TEST-001", "PROG1000");

		assertEquals("admissions@example.invalid", sender.message.getTo()[0]);
		assertEquals("Request Programme Postponement", sender.message.getSubject());
		org.junit.Assert.assertTrue(sender.message.getText().contains("Programme ID: PROG1000"));
	}

	@Test
	public void lecturerNotificationNamesStudentProgrammeModulesTypeAndDateAndHonoursTestMode() {
		LecturerNotification notification = new LecturerNotification(
				new Lecturer("L001", "Ann", "Lee", "ann@example.invalid"), "TEST-001", "Test Student", "PROGRAMME",
				"PROG1000_Y1", new java.util.Date(0L));
		notification.getModuleNames().add("Databases");
		notification.getModuleNames().add("Networks");

		RecordingJavaMailSender sender = new RecordingJavaMailSender();
		configuredMail(sender, false).sendLecturerNotificationMail(notification);
		assertEquals("ann@example.invalid", sender.message.getTo()[0]);
		String text = sender.message.getText();
		org.junit.Assert.assertTrue(text.contains("Test Student (TEST-001)"));
		org.junit.Assert.assertTrue(text.contains("Programme postponement"));
		org.junit.Assert.assertTrue(text.contains("PROG1000_Y1"));
		org.junit.Assert.assertTrue(text.contains("Databases, Networks"));
		org.junit.Assert.assertTrue(text.contains("Submitted: 01 Jan 1970"));

		sender = new RecordingJavaMailSender();
		configuredMail(sender, true).sendLecturerNotificationMail(notification);
		assertEquals("Test mode must never email real lecturers", TEST_RECIPIENT, sender.message.getTo()[0]);

		sender = new RecordingJavaMailSender();
		notification = new LecturerNotification(new Lecturer("L002", "Bo", "Kay", " "), "TEST-001", "Test Student",
				"MODULE", "PROG1000_Y1", null);
		try {
			configuredMail(sender, false).sendLecturerNotificationMail(notification);
			org.junit.Assert.fail("Missing lecturer email must be reported");
		} catch (MailPreparationException expected) {
			org.junit.Assert.assertNull(sender.message);
		}
	}

	@Test(expected = MailPreparationException.class)
	public void testModeRequiresExplicitTestRecipient() {
		RecordingJavaMailSender sender = new RecordingJavaMailSender();
		Mail mail = configuredMail(sender, true);
		ReflectionTestUtils.setField(mail, "testRecipient", " ");

		mail.sendModulePostponementMail("Test Student", "TEST-001", "COMP1000", 12345);
	}

	private Mail configuredMail(RecordingJavaMailSender sender, boolean testMode) {
		Mail mail = new Mail();
		ReflectionTestUtils.setField(mail, "mailSender", sender);
		ReflectionTestUtils.setField(mail, "fromAddress", "test-sender@example.invalid");
		ReflectionTestUtils.setField(mail, "admissionsAddress", "admissions@example.invalid");
		ReflectionTestUtils.setField(mail, "testMode", testMode);
		ReflectionTestUtils.setField(mail, "testRecipient", TEST_RECIPIENT);
		return mail;
	}

	private static class RecordingJavaMailSender implements JavaMailSender {
		private SimpleMailMessage message;

		@Override
		public void send(SimpleMailMessage message) {
			this.message = message;
		}

		@Override
		public void send(SimpleMailMessage... messages) {
			this.message = messages[0];
		}

		@Override
		public MimeMessage createMimeMessage() {
			throw new UnsupportedOperationException();
		}

		@Override
		public MimeMessage createMimeMessage(InputStream contentStream) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void send(MimeMessage mimeMessage) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void send(MimeMessage... mimeMessages) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void send(org.springframework.mail.javamail.MimeMessagePreparator preparator) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void send(org.springframework.mail.javamail.MimeMessagePreparator... preparators) {
			throw new UnsupportedOperationException();
		}
	}
}
