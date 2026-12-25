package com.postponementsystem.mvc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;

public class AutonomousUiTestEnvironmentTest {

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	@Test
	public void copiesWebappWithoutTouchingOrCopyingUploadedForms() throws Exception {
		Path source = temporaryFolder.newFolder("source").toPath();
		Path uploads = Files.createDirectories(source.resolve(Path.of("WEB-INF", "uploadedForms")));
		Path original = Files.writeString(uploads.resolve("existing.pdf"), "existing upload");
		Files.writeString(source.resolve("index.jsp"), "webapp");
		Path destination = temporaryFolder.getRoot().toPath().resolve("isolated");

		AutonomousUiTestEnvironment.copyWebapp(source, destination);

		assertEquals("existing upload", Files.readString(original));
		assertFalse(Files.exists(destination.resolve(Path.of("WEB-INF", "uploadedForms"))));
		assertEquals("webapp", Files.readString(destination.resolve("index.jsp")));
	}

	@Test
	public void testMailSenderFailsWithoutDeliveringMail() {
		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo("test@example.test");
		assertThrows(MailSendException.class, () ->
				new AutonomousUiTestEnvironment.DisabledMailSender().send(message));
	}

	@Test
	public void loadEnvironmentRejectsNonLocalOrNonTestDatabases() {
		assertThrows(IllegalArgumentException.class, () ->
				new AutonomousUiTestEnvironment("postgresql://test:test@db.example.test/postponement_test"));
		assertThrows(IllegalArgumentException.class, () ->
				new AutonomousUiTestEnvironment("postgresql://test:test@127.0.0.1/production"));
	}
}
