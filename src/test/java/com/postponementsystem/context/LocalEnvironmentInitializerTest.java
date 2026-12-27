package com.postponementsystem.context;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.springframework.core.io.FileSystemResourceLoader;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.context.support.XmlWebApplicationContext;

import com.postponementsystem.repository.HerokuDataSourceFactory;
import com.postponementsystem.service.GoogleDriveDocumentStorage;

public class LocalEnvironmentInitializerTest {

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	@Test
	public void loadsOnlyWhenEnabledAndExistingPropertiesTakePrecedence() throws Exception {
		Path file = temporaryFolder.newFile(".env").toPath();
		Files.writeString(file, "DATABASE_URL=postgresql://test:test@localhost/test?sslmode=require&x=y\n"
				+ "GOOGLE_DRIVE_FOLDER_ID=local-folder\nGOOGLE_OAUTH_CLIENT_ID=value=with=equals\n");
		MockEnvironment environment = new MockEnvironment()
				.withProperty("postponement.dotEnvPath", file.toString())
				.withProperty("DATABASE_URL", "existing-value");
		XmlWebApplicationContext context = new XmlWebApplicationContext();
		context.setEnvironment(environment);

		LocalEnvironmentInitializer initializer = new LocalEnvironmentInitializer();
		initializer.initialize(context);
		assertNull(environment.getProperty("GOOGLE_DRIVE_FOLDER_ID"));

		environment.setProperty("postponement.loadDotEnv", "true");
		initializer.initialize(context);
		assertEquals("existing-value", environment.getProperty("DATABASE_URL"));
		assertEquals("local-folder", environment.getProperty("GOOGLE_DRIVE_FOLDER_ID"));
		assertEquals("value=with=equals", environment.getProperty("GOOGLE_OAUTH_CLIENT_ID"));
	}

	@Test
	public void failsClearlyWhenEnabledFileIsMissing() {
		MockEnvironment environment = new MockEnvironment()
				.withProperty("postponement.loadDotEnv", "true")
				.withProperty("postponement.dotEnvPath", temporaryFolder.getRoot().toPath().resolve("missing").toString());
		XmlWebApplicationContext context = new XmlWebApplicationContext();
		context.setEnvironment(environment);
		assertThrows(IllegalStateException.class, () -> new LocalEnvironmentInitializer().initialize(context));
	}

	@Test
	public void loadedValuesReachSpringDataSourceAndEnvironment() throws Exception {
		Path file = temporaryFolder.newFile(".env").toPath();
		Files.writeString(file, "DATABASE_URL=postgresql://test:test@db.example/test?sslmode=require&x=y\n"
				+ "GOOGLE_DRIVE_FOLDER_ID=folder\nGOOGLE_OAUTH_CLIENT_ID=client\n"
				+ "GOOGLE_OAUTH_CLIENT_SECRET=secret\nGOOGLE_OAUTH_REFRESH_TOKEN=refresh\n");
		MockEnvironment environment = new MockEnvironment()
				.withProperty("postponement.loadDotEnv", "true")
				.withProperty("postponement.dotEnvPath", file.toString())
				.withProperty("DYNO", "web.1");
		XmlWebApplicationContext context = new XmlWebApplicationContext();
		context.setEnvironment(environment);
		context.setServletContext(new MockServletContext(
				new File("src/main/webapp").getAbsolutePath(), new FileSystemResourceLoader()));
		context.setConfigLocation("/WEB-INF/root-context.xml");
		new LocalEnvironmentInitializer().initialize(context);
		try {
			context.refresh();
			assertEquals("jdbc:postgresql://db.example/test?sslmode=require&x=y",
					context.getBean(HerokuDataSourceFactory.class).getUrl());
			assertTrue(context.getBean(GoogleDriveDocumentStorage.class).isEnabled());
		} finally {
			context.close();
		}
	}

	@Test
	public void emptyDatabaseOverrideUsesMysqlWhileLoadingLocalStripeKey() throws Exception {
		Path file = temporaryFolder.newFile(".env").toPath();
		Files.writeString(file, "DATABASE_URL=postgresql://test:test@db.example/test\nSTRIPE_SECRET_KEY=local-test-key\n");
		MockEnvironment environment = new MockEnvironment()
				.withProperty("postponement.loadDotEnv", "true")
				.withProperty("postponement.dotEnvPath", file.toString())
				.withProperty("DATABASE_URL", "")
				.withProperty("jdbc.driverClassName", "com.mysql.cj.jdbc.Driver")
				.withProperty("jdbc.url", "jdbc:mysql://127.0.0.1:3307/test")
				.withProperty("jdbc.username", "test")
				.withProperty("jdbc.password", "test");
		XmlWebApplicationContext context = new XmlWebApplicationContext();
		context.setEnvironment(environment);
		context.setServletContext(new MockServletContext(
				new File("src/main/webapp").getAbsolutePath(), new FileSystemResourceLoader()));
		context.setConfigLocation("/WEB-INF/root-context.xml");
		new LocalEnvironmentInitializer().initialize(context);
		try {
			context.refresh();
			assertEquals("jdbc:mysql://127.0.0.1:3307/test", context.getBean(HerokuDataSourceFactory.class).getUrl());
			assertEquals("local-test-key", environment.getProperty("STRIPE_SECRET_KEY"));
		} finally {
			context.close();
		}
	}
}
