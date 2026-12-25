package com.postponementsystem.mvc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.net.ServerSocket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Assume;
import org.junit.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.zaxxer.hikari.HikariDataSource;

/** Opt-in HTTP workload. It creates and removes only uniquely named synthetic records. */
public class PostgresqlHttpLoadTest {
	private static final String PASSWORD = "synthetic-load-password";
	private static final Pattern CSRF = Pattern.compile("<meta name=\"_csrf\" content=\"([^\"]+)\"");
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private static final int STUDENTS = 70;
	private static final int LECTURERS = 20;
	private static final int ADMINS = 10;

	private record User(String name, String role, int index, String cookie, String csrf) {
		User authenticated(String cookie, String csrf) {
			return new User(name, role, index, cookie, csrf);
		}
	}

	private record Result(long millis, int status, String error) {
	}

	@Test
	public void oneHundredAuthenticatedUsers() throws Throwable {
		String databaseUrl = System.getenv("POSTPONEMENT_POSTGRES_LOAD_URL");
		Assume.assumeTrue("Set POSTPONEMENT_POSTGRES_LOAD_URL for the dedicated local test database",
				databaseUrl != null && !databaseUrl.isBlank());
		AutonomousUiTestEnvironment environment = new AutonomousUiTestEnvironment(databaseUrl);
		String oldBase = System.getProperty("postponement.ui.baseUrl");
		int port;
		try (ServerSocket socket = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
			port = socket.getLocalPort();
		}
		String base = "http://127.0.0.1:" + port + "/PostponementSystem";
		System.setProperty("postponement.ui.baseUrl", base);
		String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 5).toUpperCase();
		String programme = "P" + suffix;
		String semester = "T" + suffix;
		int firstCrn = 1000000000 + (int) (Long.parseLong(suffix, 16) * 100L);
		long firstUserId = 2000000000L + Long.parseLong(suffix, 16) * 100L;
		List<User> users = users(suffix);
		int[] applications = new int[STUDENTS];
		boolean seeded = false;
		try {
			environment.before();
			HikariDataSource dataSource = environment.dataSource();
			seed(dataSource, users, programme, semester, suffix, firstCrn, firstUserId, applications);
			seeded = true;
			List<User> authenticated = loginAll(base, users);
			assertEquals("each user must have a distinct session", 100,
					authenticated.stream().map(User::cookie).distinct().count());
			AtomicInteger peakActive = new AtomicInteger();
			AtomicInteger peakWaiting = new AtomicInteger();
			ScheduledExecutorService monitor = Executors.newSingleThreadScheduledExecutor();
			monitor.scheduleAtFixedRate(() -> {
				var pool = dataSource.getHikariPoolMXBean();
				peakActive.accumulateAndGet(pool.getActiveConnections(), Math::max);
				peakWaiting.accumulateAndGet(pool.getThreadsAwaitingConnection(), Math::max);
			}, 0, 20, TimeUnit.MILLISECONDS);
			try {
				for (int count : new int[] { 10, 50, 100 }) {
					runPhase(base, "read-" + count, authenticated.subList(0, count), applications, firstCrn, 3, 0, false);
				}
				runPhase(base, "sustained-read-100", authenticated, applications, firstCrn, 1, 10, false);
				runPhase(base, "mixed-write-burst-100", authenticated, applications, firstCrn, 1, 0, true);
				checkAuthorizationAndConflicts(base, authenticated, applications, firstCrn);
				System.out.printf("LOAD pool maximum=%d peak-active=%d peak-waiting=%d heap-used-mib=%d%n",
						dataSource.getMaximumPoolSize(), peakActive.get(), peakWaiting.get(),
						(Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576);
			} finally {
				monitor.shutdownNow();
			}
			verifyDatabase(dataSource, programme);
		} finally {
			try {
				if (seeded) {
					clean(environment.dataSource(), users, programme, semester, suffix, firstCrn, firstUserId);
				}
			} finally {
				try {
					environment.after();
				} finally {
					if (oldBase == null) {
						System.clearProperty("postponement.ui.baseUrl");
					} else {
						System.setProperty("postponement.ui.baseUrl", oldBase);
					}
				}
			}
		}
	}

	private static List<User> users(String suffix) {
		List<User> users = new ArrayList<>();
		for (int i = 0; i < STUDENTS; i++) {
			users.add(new User(String.format("S%s%02d", suffix, i), "student", i, null, null));
			if (i < LECTURERS) {
				users.add(new User(String.format("L%s%02d", suffix, i), "lecturer", i, null, null));
			}
			if (i < ADMINS) {
				users.add(new User(String.format("A%s%02d", suffix, i), "admin", i, null, null));
			}
		}
		return users;
	}

	private static String student(String suffix, int index) {
		return String.format("S%s%02d", suffix, index);
	}

	private static String lecturer(String suffix, int index) {
		return String.format("L%s%02d", suffix, index);
	}

	private static String module(String suffix, int index) {
		return String.format("M%s%02d", suffix, index);
	}

	private static void seed(HikariDataSource source, List<User> users, String programme, String semester,
			String suffix, int firstCrn, long firstUserId, int[] applications) throws Exception {
		String hash = new BCryptPasswordEncoder().encode(PASSWORD);
		try (Connection connection = source.getConnection()) {
			connection.setAutoCommit(false);
			try {
				for (int i = 0; i < LECTURERS; i++) {
					execute(connection, "insert into lecturer (lect_id, firstname, surname, lecturer_email) values (?, 'Test', 'Lecturer', 'test@example.test')", lecturer(suffix, i));
				}
				execute(connection, "insert into programme (programme_id, num_years, coord_id, prog_year) values (?, 1, ?, 1)", programme, lecturer(suffix, 0));
				execute(connection, "insert into semester (semester_id, programme_id, startdate, finishdate) values (?, ?, 'Sept', 'Dec')", semester, programme);
				for (int i = 0; i < LECTURERS; i++) {
					execute(connection, "insert into modules (module_id, crn, name, lect_id, semester_id) values (?, ?, 'Synthetic module', ?, ?)",
							module(suffix, i), firstCrn + i, lecturer(suffix, i), semester);
				}
				for (int i = 0; i < STUDENTS; i++) {
					String name = student(suffix, i);
					int assigned = i % LECTURERS;
					execute(connection, "insert into student (student_id, firstname, surname) values (?, 'Test', 'Student')", name);
					execute(connection, "insert into registration (student_id, crn, programme_id) values (?, ?, ?)", name, firstCrn + assigned, programme);
					execute(connection, "insert into registration (student_id, crn, programme_id) values (?, ?, ?)", name, firstCrn + (assigned + 1) % LECTURERS, programme);
					try (PreparedStatement insert = connection.prepareStatement("insert into postponements (student_id, lect_id, programme_id, module_id, crn, reason) values (?, ?, ?, ?, ?, 'Synthetic load test') returning pos_id")) {
						insert.setString(1, name);
						insert.setString(2, lecturer(suffix, assigned));
						insert.setString(3, programme);
						insert.setString(4, module(suffix, assigned));
						insert.setInt(5, firstCrn + assigned);
						try (ResultSet result = insert.executeQuery()) {
							result.next();
							applications[i] = result.getInt(1);
						}
					}
				}
				for (int i = 0; i < users.size(); i++) {
					User user = users.get(i);
					long id = firstUserId + i;
					execute(connection, "insert into users (user_id, username, password, enabled) values (?, ?, ?, true)", id, user.name(), hash);
					String authority = user.role().equals("student") ? "ROLE_USER"
							: user.role().equals("lecturer") ? "ROLE_LECTURER" : "ROLE_ADMIN";
					execute(connection, "insert into user_roles (user_role_id, user_id, authority) values (?, ?, ?)", id, id, authority);
				}
				connection.commit();
			} catch (Exception failure) {
				connection.rollback();
				throw failure;
			}
		}
	}

	private static void execute(Connection connection, String sql, Object... values) throws Exception {
		try (PreparedStatement statement = connection.prepareStatement(sql)) {
			for (int i = 0; i < values.length; i++) {
				statement.setObject(i + 1, values[i]);
			}
			statement.executeUpdate();
		}
	}

	private static List<User> loginAll(String base, List<User> users) throws Exception {
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			CountDownLatch start = new CountDownLatch(1);
			List<Future<User>> futures = new ArrayList<>();
			for (User user : users) {
				futures.add(executor.submit(() -> {
					start.await();
					HttpResponse<String> page = request("GET", base + "/login", null, null, null);
					assertEquals(200, page.statusCode());
					String cookie = cookie(page);
					String form = "j_username=" + encode(user.name()) + "&j_password=" + encode(PASSWORD)
							+ "&_csrf=" + encode(csrf(page.body()));
					HttpResponse<String> login = request("POST", base + "/j_spring_security_check", cookie,
							"application/x-www-form-urlencoded", form);
					assertEquals("login " + user.role(), 302, login.statusCode());
					assertTrue("login redirect should not indicate failure",
							!login.headers().firstValue("location").orElse("").contains("error"));
					cookie = cookie(login);
					HttpResponse<String> home = request("GET", base + "/home", cookie, null, null);
					assertEquals(200, home.statusCode());
					return user.authenticated(cookie, csrf(home.body()));
				}));
			}
			long started = System.nanoTime();
			start.countDown();
			List<User> authenticated = new ArrayList<>();
			for (Future<User> future : futures) {
				authenticated.add(future.get(120, TimeUnit.SECONDS));
			}
			System.out.printf("LOAD login users=%d duration-ms=%d%n", users.size(),
					TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
			return authenticated;
		}
	}

	private static void runPhase(String base, String name, List<User> users, int[] applications,
			int firstCrn, int rounds, int minimumSeconds, boolean writes) throws Exception {
		List<Result> results = Collections.synchronizedList(new ArrayList<>());
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			CountDownLatch start = new CountDownLatch(1);
			List<Future<?>> futures = new ArrayList<>();
			for (User user : users) {
				futures.add(executor.submit(() -> {
					start.await();
					long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(minimumSeconds);
					for (int round = 0; round < rounds || (minimumSeconds > 0 && System.nanoTime() < until); round++) {
						String path;
						String method = "GET";
						String body = null;
						int expected = 200;
						if (writes && user.role().equals("lecturer")) {
							path = "/api/postponements/" + applications[user.index()] + "/decision";
							method = "PUT";
							body = "{\"decision\":\"APPROVED\"}";
						} else if (writes && user.role().equals("admin")) {
							String student = users.stream().filter(u -> u.role().equals("student") && u.index() == user.index() + 20)
									.findFirst().orElseThrow().name();
							path = "/api/postponements";
							method = "POST";
							body = "{\"type\":\"MODULE\",\"studentId\":\"" + student + "\",\"crn\":"
									+ (firstCrn + (user.index() + 21) % LECTURERS) + ",\"reason\":\"Synthetic load test\"}";
							expected = 201;
						} else {
							path = user.role().equals("student") ? "/api/postponements/mine"
									: user.role().equals("lecturer") ? "/api/postponements/pending" : "/api/postponements";
						}
						long begun = System.nanoTime();
						try {
							HttpResponse<String> response = request(method, base + path, user.cookie(),
									body == null ? null : "application/json", body, user.csrf());
							String error = response.statusCode() == expected ? "" : "expected " + expected;
							if (user.role().equals("student") && response.statusCode() == 200
									&& !response.body().contains("\"studentId\":\"" + user.name() + "\"")) {
								error = "student response did not contain own application";
							}
							if (user.role().equals("student") && response.statusCode() == 200) {
								for (User other : users) {
									if (other.role().equals("student") && !other.name().equals(user.name())
											&& response.body().contains("\"studentId\":\"" + other.name() + "\"")) {
										error = "student response contained another student's data";
									}
								}
							}
							results.add(new Result(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - begun), response.statusCode(), error));
						} catch (Exception failure) {
							results.add(new Result(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - begun), 0,
									failure.getClass().getSimpleName() + ": " + failure.getMessage()));
						}
					}
					return null;
				}));
			}
			long begun = System.nanoTime();
			start.countDown();
			for (Future<?> future : futures) {
				future.get(120, TimeUnit.SECONDS);
			}
			long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - begun);
			List<Long> times = results.stream().map(Result::millis).sorted().toList();
			List<Result> failures = results.stream().filter(result -> !result.error().isEmpty()).toList();
			System.out.printf("LOAD %s users=%d requests=%d duration-ms=%d p50-ms=%d p95-ms=%d max-ms=%d errors=%d%n",
					name, users.size(), results.size(), elapsed, percentile(times, 0.50), percentile(times, 0.95),
					times.get(times.size() - 1), failures.size());
			for (Result failure : failures.stream().limit(10).toList()) {
				System.out.printf("LOAD failure phase=%s status=%d error=%s%n", name, failure.status(), failure.error());
			}
			assertEquals("unexpected responses in " + name, 0, failures.size());
		}
	}

	private static long percentile(List<Long> values, double percentile) {
		return values.get(Math.max(0, (int) Math.ceil(values.size() * percentile) - 1));
	}

	private static void checkAuthorizationAndConflicts(String base, List<User> users, int[] applications,
			int firstCrn) throws Exception {
		User student = user(users, "student", 0);
		assertEquals(403, request("GET", base + "/api/postponements/" + applications[1],
				student.cookie(), null, null).statusCode());
		assertEquals(403, request("GET", base + "/api/students", student.cookie(), null, null).statusCode());

		User lecturer = user(users, "lecturer", 0);
		User admin = user(users, "admin", 0);
		String decisionUrl = base + "/api/postponements/" + applications[20] + "/decision";
		List<Integer> decisions = compete(
				() -> request("PUT", decisionUrl, lecturer.cookie(), "application/json",
						"{\"decision\":\"APPROVED\"}", lecturer.csrf()).statusCode(),
				() -> request("PUT", decisionUrl, admin.cookie(), "application/json",
						"{\"decision\":\"REJECTED\",\"rejectionReason\":\"Synthetic conflict\"}", admin.csrf()).statusCode());
		assertEquals(List.of(200, 409), decisions);

		User otherAdmin = user(users, "admin", 1);
		String studentId = user(users, "student", 30).name();
		String body = "{\"type\":\"MODULE\",\"studentId\":\"" + studentId + "\",\"crn\":"
				+ (firstCrn + 11) + ",\"reason\":\"Synthetic duplicate\"}";
		List<Integer> submissions = compete(
				() -> request("POST", base + "/api/postponements", admin.cookie(), "application/json", body, admin.csrf()).statusCode(),
				() -> request("POST", base + "/api/postponements", otherAdmin.cookie(), "application/json", body, otherAdmin.csrf()).statusCode());
		assertEquals("a duplicate must be rejected", List.of(201, 400), submissions);
		System.out.printf("LOAD authorization=2/2 decision-conflicts=%s duplicate-submissions=%s%n", decisions, submissions);
	}

	private static User user(List<User> users, String role, int index) {
		return users.stream().filter(user -> user.role().equals(role) && user.index() == index).findFirst().orElseThrow();
	}

	private static List<Integer> compete(java.util.concurrent.Callable<Integer> first,
			java.util.concurrent.Callable<Integer> second) throws Exception {
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			CountDownLatch start = new CountDownLatch(1);
			Future<Integer> left = executor.submit(() -> { start.await(); return first.call(); });
			Future<Integer> right = executor.submit(() -> { start.await(); return second.call(); });
			start.countDown();
			List<Integer> statuses = new ArrayList<>(List.of(left.get(60, TimeUnit.SECONDS), right.get(60, TimeUnit.SECONDS)));
			Collections.sort(statuses);
			return statuses;
		}
	}

	private static HttpResponse<String> request(String method, String url, String cookie, String contentType,
			String body, String... csrf) throws Exception {
		HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60));
		if (cookie != null) {
			builder.header("Cookie", cookie);
		}
		if (contentType != null) {
			builder.header("Content-Type", contentType);
		}
		if (csrf.length > 0) {
			builder.header("X-CSRF-TOKEN", csrf[0]);
		}
		builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
		return HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
	}

	private static String cookie(HttpResponse<?> response) {
		return response.headers().allValues("set-cookie").stream().filter(value -> value.startsWith("JSESSIONID="))
				.findFirst().orElseThrow(() -> new IllegalStateException("Missing session cookie")).split(";", 2)[0];
	}

	private static String csrf(String html) {
		Matcher matcher = CSRF.matcher(html);
		if (!matcher.find()) {
			throw new IllegalStateException("Missing CSRF token");
		}
		return matcher.group(1);
	}

	private static String encode(String value) {
		return URLEncoder.encode(value, StandardCharsets.UTF_8);
	}

	private static void verifyDatabase(HikariDataSource source, String programme) throws Exception {
		try (Connection connection = source.getConnection();
				PreparedStatement query = connection.prepareStatement("select count(*), count(*) filter (where approved in ('True', 'Rejected')) from postponements where programme_id=?")) {
			query.setString(1, programme);
			try (ResultSet result = query.executeQuery()) {
				assertTrue(result.next());
				assertEquals(STUDENTS + ADMINS + 1, result.getInt(1));
				assertEquals(LECTURERS + 1, result.getInt(2));
			}
		}
	}

	private static void clean(HikariDataSource source, List<User> users, String programme, String semester,
			String suffix, int firstCrn, long firstUserId) throws Exception {
		try (Connection connection = source.getConnection()) {
			connection.setAutoCommit(false);
			try {
				execute(connection, "delete from postponement_history where pos_id in (select pos_id from postponements where programme_id=?)", programme);
				execute(connection, "delete from postponements where programme_id=?", programme);
				for (int i = 0; i < users.size(); i++) {
					execute(connection, "delete from user_roles where user_id=?", firstUserId + i);
					execute(connection, "delete from users where user_id=? and username=?", firstUserId + i, users.get(i).name());
				}
				for (int i = 0; i < STUDENTS; i++) {
					execute(connection, "delete from registration where student_id=?", student(suffix, i));
					execute(connection, "delete from student where student_id=?", student(suffix, i));
				}
				for (int i = 0; i < LECTURERS; i++) {
					execute(connection, "delete from modules where module_id=? and crn=?", module(suffix, i), firstCrn + i);
				}
				execute(connection, "delete from semester where semester_id=?", semester);
				execute(connection, "delete from programme where programme_id=?", programme);
				for (int i = 0; i < LECTURERS; i++) {
					execute(connection, "delete from lecturer where lect_id=?", lecturer(suffix, i));
				}
				connection.commit();
				assertEquals("synthetic programme was not cleaned up", 0,
						count(connection, "select count(*) from programme where programme_id=?", programme));
				for (int i = 0; i < users.size(); i++) {
					assertEquals("synthetic account was not cleaned up", 0,
							count(connection, "select count(*) from users where user_id=?", firstUserId + i));
				}
			} catch (Exception failure) {
				connection.rollback();
				throw failure;
			}
		}
	}

	private static int count(Connection connection, String sql, Object value) throws Exception {
		try (PreparedStatement statement = connection.prepareStatement(sql)) {
			statement.setObject(1, value);
			try (ResultSet result = statement.executeQuery()) {
				result.next();
				return result.getInt(1);
			}
		}
	}
}
