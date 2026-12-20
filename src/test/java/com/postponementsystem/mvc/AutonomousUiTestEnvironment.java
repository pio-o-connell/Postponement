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
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;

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

final class AutonomousUiTestEnvironment extends ExternalResource {
	private static final String DEFAULT_BASE_URL = "http://localhost:8080/PostponementSystem";
	private static final String JDBC_URL = "jdbc:hsqldb:mem:postponement-ui-tests;sql.syntax_mys=true";
	private static final String JDBC_USERNAME = "SA";
	private static final String JDBC_PASSWORD = "";
	private static final Duration STARTUP_TIMEOUT = Duration.ofSeconds(30);

	private Tomcat tomcat;
	private Path tomcatBaseDirectory;
	private boolean databaseInitialized;

	@Override
	protected void before() throws Throwable {
		try {
			deleteUploadedForms();
			configureDatabaseProperties();
			initializeDatabase();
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
			deleteUploadedForms();
		} catch (Exception exception) {
			throw new AssertionError("Could not clean up the autonomous UI test environment.", exception);
		}
	}

	// The app writes uploads named by the in-memory postponement id into the served webapp folder;
	// leftovers from a previous run would make the next run fail with FileAlreadyExistsException.
	private static void deleteUploadedForms() throws IOException {
		Path uploads = Path.of("src", "main", "webapp", "WEB-INF", "uploadedForms").toAbsolutePath();
		if (!Files.isDirectory(uploads)) {
			return;
		}
		try (var files = Files.walk(uploads)) {
			for (Path path : (Iterable<Path>) files.filter(p -> !p.equals(uploads))
					.sorted(Comparator.reverseOrder())::iterator) {
				Files.deleteIfExists(path);
			}
		}
	}

	private static void configureDatabaseProperties() {
		System.setProperty("jdbc.driverClassName", "org.hsqldb.jdbc.JDBCDriver");
		System.setProperty("jdbc.url", JDBC_URL);
		System.setProperty("jdbc.username", JDBC_USERNAME);
		System.setProperty("jdbc.password", JDBC_PASSWORD);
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
		tomcat = new Tomcat();
		tomcat.setBaseDir(tomcatBaseDirectory.toString());
		tomcat.setPort(port);
		tomcat.getConnector();

		Context context = tomcat.addWebapp(contextPath, webappDirectory.getPath());
		StandardRoot resources = new StandardRoot(context);
		resources.addPreResources(new DirResourceSet(resources, "/WEB-INF/classes",
				classesDirectory.toString(), "/"));
		context.setResources(resources);
		tomcat.start();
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
		if (failure != null) {
			throw failure;
		}
	}
}
