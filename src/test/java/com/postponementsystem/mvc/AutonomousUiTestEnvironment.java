package com.postponementsystem.mvc;

import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.FileVisitResult;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.startup.Tomcat;
import org.apache.catalina.webresources.DirResourceSet;
import org.apache.catalina.webresources.StandardRoot;
import org.junit.rules.ExternalResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;

public final class AutonomousUiTestEnvironment extends ExternalResource {
	private static final String DEFAULT_BASE_URL = "http://localhost:8080/PostponementSystem";
	private static final String JDBC_URL = "jdbc:hsqldb:mem:postponement-ui-tests;sql.syntax_mys=true";
	private static final String JDBC_USERNAME = "SA";
	private static final String JDBC_PASSWORD = "";
	private static final Duration STARTUP_TIMEOUT = Duration.ofSeconds(30);

	private Tomcat tomcat;
	private Context webContext;
	private Path tomcatBaseDirectory;
	private boolean databaseInitialized;
	private final Map<String, String> originalProperties = new LinkedHashMap<>();
	private final String postgresUrl;

	public AutonomousUiTestEnvironment() {
		this.postgresUrl = null;
	}

	AutonomousUiTestEnvironment(String postgresUrl) {
		URI database = URI.create(postgresUrl);
		if (!("postgres".equals(database.getScheme()) || "postgresql".equals(database.getScheme()))
				|| !"127.0.0.1".equals(database.getHost())
				|| !"/postponement_test".equals(database.getPath()) || database.getUserInfo() == null) {
			throw new IllegalArgumentException("Load tests require the dedicated loopback postponement_test database");
		}
		this.postgresUrl = postgresUrl;
	}

	@Override
	protected void before() throws Throwable {
		try {
			configureDatabaseProperties();
			if (postgresUrl == null) {
				initializeDatabase();
			}
			startTomcat();
			awaitApplication();
		} catch (Throwable failure) {
			try {
				shutdown();
			} catch (Throwable cleanupFailure) {
				failure.addSuppressed(cleanupFailure);
			}
			throw failure;
		}
	}

	@Override
	protected void after() {
		try {
			shutdown();
		} catch (Exception exception) {
			throw new AssertionError("Could not clean up the autonomous UI test environment.", exception);
		}
	}

	private void configureDatabaseProperties() {
		setTestProperty("DATABASE_URL", postgresUrl == null ? "" : postgresUrl);
		setTestProperty("DYNO", "");
		setTestProperty("SMTP_USERNAME", "");
		setTestProperty("SMTP_PASSWORD", "");
		setTestProperty("SMTP_FROM", "test@example.test");
		setTestProperty("SMTP_ADMISSIONS_TO", "test@example.test");
		setTestProperty("SMTP_TEST_MODE", "true");
		setTestProperty("SMTP_TEST_RECIPIENT", "test@example.test");
		setTestProperty("postponement.database.properties", "classpath:prop.properties");
		setTestProperty("jdbc.driverClassName", "org.hsqldb.jdbc.JDBCDriver");
		setTestProperty("jdbc.url", JDBC_URL);
		setTestProperty("jdbc.username", JDBC_USERNAME);
		setTestProperty("jdbc.password", JDBC_PASSWORD);
	}

	private void setTestProperty(String name, String value) {
		originalProperties.put(name, System.getProperty(name));
		System.setProperty(name, value);
	}

	private void initializeDatabase() {
		DriverManagerDataSource dataSource = new DriverManagerDataSource();
		dataSource.setDriverClassName("org.hsqldb.jdbc.JDBCDriver");
		dataSource.setUrl(JDBC_URL);
		dataSource.setUsername(JDBC_USERNAME);
		dataSource.setPassword(JDBC_PASSWORD);

		databaseInitialized = true;
		ResourceDatabasePopulator schema = new ResourceDatabasePopulator(
				new ClassPathResource("test-schema.sql"));
		DatabasePopulatorUtils.execute(schema, dataSource);
	}

	private void startTomcat() throws Exception {
		URI baseUrl = URI.create(System.getProperty("postponement.ui.baseUrl", DEFAULT_BASE_URL));
		if (!"http".equalsIgnoreCase(baseUrl.getScheme()) || baseUrl.getHost() == null
				|| !InetAddress.getByName(baseUrl.getHost()).isLoopbackAddress()) {
			throw new IllegalArgumentException("The UI test application URL must use a loopback HTTP address.");
		}

		int port = baseUrl.getPort() < 0 ? 8080 : baseUrl.getPort();
		verifyPortAvailable(port);

		String contextPath = baseUrl.getPath().replaceAll("/+$", "");
		File webappDirectory = new File("src/main/webapp").getAbsoluteFile();
		Path buildDirectory = Path.of(System.getProperty("postponement.build.directory", "target"));
		Path classesDirectory = buildDirectory.resolve("classes").toAbsolutePath();
		if (!webappDirectory.isDirectory() || !Files.isDirectory(classesDirectory)) {
			throw new IllegalStateException("Compiled web application resources are missing. Run Maven test compilation first.");
		}

		tomcatBaseDirectory = Files.createTempDirectory("postponement-ui-tomcat-");
		Path isolatedWebapp = tomcatBaseDirectory.resolve("webapp");
		copyWebapp(webappDirectory.toPath(), isolatedWebapp);
		disableMail(isolatedWebapp);
		tomcat = new Tomcat();
		tomcat.setBaseDir(tomcatBaseDirectory.toString());
		tomcat.setPort(port);
		if (!tomcat.getConnector().setProperty("address", InetAddress.getByName(baseUrl.getHost()).getHostAddress())) {
			throw new IllegalStateException("Could not bind the autonomous UI test server to loopback");
		}

		webContext = tomcat.addWebapp(contextPath, isolatedWebapp.toString());
		StandardRoot resources = new StandardRoot(webContext);
		resources.addPreResources(new DirResourceSet(resources, "/WEB-INF/classes",
				classesDirectory.toString(), "/"));
		webContext.setResources(resources);
		tomcat.start();
	}

	com.zaxxer.hikari.HikariDataSource dataSource() {
		return org.springframework.web.context.support.WebApplicationContextUtils
				.getRequiredWebApplicationContext(webContext.getServletContext())
				.getBean(com.zaxxer.hikari.HikariDataSource.class);
	}

	static void copyWebapp(Path source, Path destination) throws IOException {
		Path uploads = source.resolve(Path.of("WEB-INF", "uploadedForms"));
		Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
			@Override
			public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) throws IOException {
				if (directory.equals(uploads)) {
					return FileVisitResult.SKIP_SUBTREE;
				}
				Files.createDirectories(destination.resolve(source.relativize(directory)));
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
				if (!attributes.isRegularFile()) {
					throw new IOException("Unsupported webapp resource: " + file);
				}
				Files.copy(file, destination.resolve(source.relativize(file)));
				return FileVisitResult.CONTINUE;
			}
		});
	}

	private static void disableMail(Path webapp) throws IOException {
		Path configuration = webapp.resolve(Path.of("WEB-INF", "root-context.xml"));
		String xml = Files.readString(configuration);
		String original = "class=\"org.springframework.mail.javamail.JavaMailSenderImpl\"";
		if (!xml.contains(original)) {
			throw new IOException("Could not isolate the UI test mail sender");
		}
		Files.writeString(configuration, xml.replace(original,
				"class=\"" + DisabledMailSender.class.getName() + "\""));
	}

	public static class DisabledMailSender extends JavaMailSenderImpl {
		@Override
		protected void doSend(jakarta.mail.internet.MimeMessage[] messages, Object[] originals) {
			throw new MailSendException("Email delivery is disabled in autonomous UI tests");
		}
	}

	private static void verifyPortAvailable(int port) throws IOException {
		try (ServerSocket socket = new ServerSocket()) {
			socket.setReuseAddress(false);
			socket.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), port));
		} catch (IOException exception) {
			throw new IOException("Cannot start autonomous UI tests: localhost port " + port
					+ " is already in use.", exception);
		}
	}

	private void awaitApplication() throws Exception {
		URI baseUrl = URI.create(System.getProperty("postponement.ui.baseUrl", DEFAULT_BASE_URL));
		URL readinessUrl = baseUrl.resolve(baseUrl.getPath().replaceAll("/+$", "") + "/home").toURL();
		Instant deadline = Instant.now().plus(STARTUP_TIMEOUT);
		int lastStatus = -1;
		IOException lastFailure = null;

		while (Instant.now().isBefore(deadline)) {
			HttpURLConnection connection = null;
			try {
				connection = (HttpURLConnection) readinessUrl.openConnection();
				connection.setConnectTimeout(1000);
				connection.setReadTimeout(1000);
				connection.setInstanceFollowRedirects(true);
				lastStatus = connection.getResponseCode();
				if (lastStatus >= 200 && lastStatus < 400) {
					System.out.println("Autonomous UI test application ready at " + readinessUrl);
					return;
				}
			} catch (IOException exception) {
				lastFailure = exception;
			} finally {
				if (connection != null) {
					connection.disconnect();
				}
			}
			Thread.sleep(250);
		}

		throw new IOException("The autonomous UI test application did not become ready at "
				+ readinessUrl + " (last HTTP status " + lastStatus + ").", lastFailure);
	}

	private void shutdown() throws Exception {
		Exception failure = null;
		if (tomcat != null) {
			try {
				if (tomcat.getServer().getState().isAvailable()) {
					tomcat.stop();
				}
			} catch (LifecycleException exception) {
				failure = new Exception("Could not stop the autonomous UI test application.", exception);
			}
			try {
				tomcat.destroy();
			} catch (LifecycleException exception) {
				if (failure == null) {
					failure = new Exception("Could not destroy the autonomous UI test application.", exception);
				} else {
					failure.addSuppressed(exception);
				}
			} finally {
				tomcat = null;
			}
		}
		if (databaseInitialized) {
			try (Connection connection = DriverManager.getConnection(JDBC_URL, JDBC_USERNAME, JDBC_PASSWORD);
					Statement statement = connection.createStatement()) {
				statement.execute("SHUTDOWN");
			} catch (Exception exception) {
				if (failure == null) {
					failure = new Exception("Could not shut down the autonomous UI test database.", exception);
				} else {
					failure.addSuppressed(exception);
				}
				databaseInitialized = false;
			}
			databaseInitialized = false;
		}
		if (tomcatBaseDirectory != null) {
			try (var paths = Files.walk(tomcatBaseDirectory)) {
				for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
					Files.deleteIfExists(path);
				}
			} catch (IOException exception) {
				if (failure == null) {
					failure = new Exception("Could not remove the temporary UI test server directory.", exception);
				} else {
					failure.addSuppressed(exception);
				}
			}
			tomcatBaseDirectory = null;
		}
		for (Map.Entry<String, String> property : originalProperties.entrySet()) {
			if (property.getValue() == null) {
				System.clearProperty(property.getKey());
			} else {
				System.setProperty(property.getKey(), property.getValue());
			}
		}
		originalProperties.clear();
		if (failure != null) {
			throw failure;
		}
	}
}
