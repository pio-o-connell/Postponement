package com.postponementsystem.context;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.springframework.core.io.FileSystemResourceLoader;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.support.XmlWebApplicationContext;

import com.postponementsystem.exceptions.InvalidPostponementStateException;
import com.postponementsystem.service.PostponementService;

/** Opt-in test: the configured PostgreSQL database must be disposable. */
public class PostgresqlConcurrencyTest {

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	@Test
	public void competingSubmissionsAndDecisionsUseIndependentTransactions() throws Exception {
		String url = System.getenv("POSTPONEMENT_POSTGRES_TEST_URL");
		Assume.assumeTrue("Set POSTPONEMENT_POSTGRES_TEST_URL only for a disposable database",
				url != null && !url.isBlank());

		String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 7).toUpperCase();
		String student = "S" + suffix;
		String lecturer = "L" + suffix;
		String programme = "P" + suffix;
		String semester = "T" + suffix;
		String module = "M" + suffix;
		String secondModule = "N" + suffix;
		int crn = 1000000000 + (int) (Long.parseLong(suffix, 16) % 1000000000);
		int secondCrn = crn + 1;
		XmlWebApplicationContext context = new XmlWebApplicationContext();
		context.setEnvironment(new MockEnvironment().withProperty("DATABASE_URL", url));
		context.setServletContext(new MockServletContext(
				new File("src/main/webapp").getAbsolutePath(), new FileSystemResourceLoader()));
		context.setConfigLocation("/WEB-INF/root-context.xml");
		boolean fixturesCreated = false;
		try {
			context.refresh();
			DataSource source = context.getBean(DataSource.class);
			JdbcTemplate jdbc = new JdbcTemplate(source);
			TransactionTemplate transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
			try (Connection connection = source.getConnection()) {
				assertEquals(Connection.TRANSACTION_READ_COMMITTED, connection.getTransactionIsolation());
			}
			transaction.execute(status -> {
				jdbc.update("insert into lecturer (Lect_ID, Firstname, Surname, Lecturer_Email) values (?, ?, ?, ?)",
						lecturer, "Test", "Lecturer", "test@example.test");
				jdbc.update("insert into student (Student_ID, Firstname, Surname) values (?, ?, ?)",
						student, "Test", "Student");
				jdbc.update("insert into programme (Programme_ID, Num_Years, Coord_ID, Prog_Year) values (?, ?, ?, ?)",
						programme, 1, lecturer, 1);
				jdbc.update("insert into semester (Semester_ID, Programme_ID, StartDate, FinishDate) values (?, ?, ?, ?)",
						semester, programme, "Sept", "Dec");
				jdbc.update("insert into modules (Module_ID, CRN, Name, Lect_ID, Semester_ID) values (?, ?, ?, ?, ?)",
						module, crn, "Test module", lecturer, semester);
				jdbc.update("insert into modules (Module_ID, CRN, Name, Lect_ID, Semester_ID) values (?, ?, ?, ?, ?)",
						secondModule, secondCrn, "Another test module", lecturer, semester);
				jdbc.update("insert into registration (Student_ID, CRN, Programme_ID) values (?, ?, ?)",
						student, crn, programme);
				return null;
			});
			fixturesCreated = true;
			PostponementService service = context.getBean(PostponementService.class);
			Path directory = temporaryFolder.newFolder().toPath();
			Callable<Boolean> directInsert = () -> {
				try {
					jdbc.update("insert into postponements (Student_ID, Lect_ID, Programme_ID, Module_ID) "
							+ "values (?, ?, ?, ?)", student, lecturer, programme, module);
					return true;
				} catch (DataIntegrityViolationException duplicate) {
					return false;
				}
			};
			assertExactlyOneSucceeds(directInsert, directInsert);
			assertEquals(Integer.valueOf(1), jdbc.queryForObject(
					"select count(*) from postponements where Student_ID=?", Integer.class, student));
			int groupId = jdbc.queryForObject("insert into programme_application "
					+ "(Student_ID, Programme_ID, Coordinator_ID, Submitted_At) values (?, ?, ?, current_timestamp) "
					+ "returning Group_ID", Integer.class, student, programme, lecturer);
			assertThrows(DataIntegrityViolationException.class,
					() -> jdbc.update("insert into postponements "
							+ "(Student_ID, Lect_ID, Programme_ID, Module_ID, Application_Type, Group_ID) "
							+ "values (?, ?, ?, ?, 'PROGRAMME', ?)",
							student, lecturer, programme, secondModule, groupId));
			jdbc.update("delete from programme_application where Group_ID=?", groupId);
			int rejectedId = jdbc.queryForObject(
					"insert into postponements (Student_ID, Lect_ID, Programme_ID, Module_ID, Approved) "
							+ "values (?, ?, ?, ?, 'Rejected') returning Pos_ID",
					Integer.class, student, lecturer, programme, module);
			assertThrows(DataIntegrityViolationException.class,
					() -> jdbc.update("update postponements set Approved='False' where Pos_ID=?", rejectedId));
			jdbc.update("delete from postponements where Student_ID=?", student);

			CountDownLatch snapshotsReady = new CountDownLatch(2);
			Callable<Boolean> repeatableReadInsert = () -> {
				try (Connection connection = source.getConnection()) {
					connection.setAutoCommit(false);
					connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
					try (PreparedStatement snapshot = connection.prepareStatement(
							"select count(*) from postponements where Student_ID=?")) {
						snapshot.setString(1, student);
						snapshot.executeQuery().close();
					}
					snapshotsReady.countDown();
					if (!snapshotsReady.await(15, TimeUnit.SECONDS)) {
						throw new IllegalStateException("Concurrent snapshots were not established");
					}
					try (PreparedStatement insert = connection.prepareStatement(
							"insert into postponements (Student_ID, Lect_ID, Programme_ID, Module_ID) values (?, ?, ?, ?)")) {
						insert.setString(1, student);
						insert.setString(2, lecturer);
						insert.setString(3, programme);
						insert.setString(4, module);
						insert.executeUpdate();
						connection.commit();
						return true;
					} catch (SQLException conflict) {
						connection.rollback();
						if ("23505".equals(conflict.getSQLState()) || "40001".equals(conflict.getSQLState())) {
							return false;
						}
						throw conflict;
					}
				}
			};
			assertExactlyOneSucceeds(repeatableReadInsert, repeatableReadInsert);
			assertEquals(Integer.valueOf(1), jdbc.queryForObject(
					"select count(*) from postponements where Student_ID=?", Integer.class, student));
			jdbc.update("delete from postponements where Student_ID=?", student);
			Callable<Boolean> submit = submission(service, student, module, crn, directory);
			Callable<Boolean> submitWithDifferentCase = submission(service, student,
					module.toLowerCase(Locale.ROOT), crn, directory);
			assertExactlyOneSucceeds(submit, submitWithDifferentCase);
			assertEquals(Integer.valueOf(1), jdbc.queryForObject(
					"select count(*) from postponements where Student_ID=? and Module_ID=?",
					Integer.class, student, module));
			IllegalArgumentException byCrn = assertThrows(IllegalArgumentException.class,
					() -> service.submitModulePostponement(student, null, crn, new byte[] {1}, directory));
			assertTrue(byCrn.getMessage().contains("pending module postponement"));
			IllegalArgumentException byProgramme = assertThrows(IllegalArgumentException.class,
					() -> service.submitProgrammePostponement(student, programme.toLowerCase(Locale.ROOT),
							new byte[] {1}, directory));
			assertTrue(byProgramme.getMessage().contains("pending programme postponement"));
			int id = jdbc.queryForObject("select Pos_ID from postponements where Student_ID=?", Integer.class, student);
			assertExactlyOneSucceeds(decide(service, id, lecturer, "True"),
					decide(service, id, lecturer, "Rejected"));
			assertEquals(Integer.valueOf(1), jdbc.queryForObject(
					"select count(*) from postponement_history where Pos_ID=? and Event_Type='DECIDED'",
					Integer.class, id));
			assertTrue(java.util.Set.of("True", "Rejected").contains(
					jdbc.queryForObject("select Approved from postponements where Pos_ID=?", String.class, id)));

			service.submitProgrammePostponement(student, programme, new byte[] {1}, directory);
			jdbc.update("insert into registration (Student_ID, CRN, Programme_ID) values (?, ?, ?)",
					student, secondCrn, programme);
			IllegalArgumentException overlapping = assertThrows(IllegalArgumentException.class,
					() -> service.submitModulePostponement(student, secondModule, secondCrn,
							new byte[] {1}, directory));
			assertTrue(overlapping.getMessage().contains("pending"));
			assertThrows(DataIntegrityViolationException.class,
					() -> jdbc.update("insert into postponements (Student_ID, Lect_ID, Programme_ID, Module_ID) "
							+ "values (?, ?, ?, ?)", student, lecturer, programme, secondModule));
		} finally {
			try {
				if (fixturesCreated) {
					JdbcTemplate jdbc = new JdbcTemplate(context.getBean(DataSource.class));
					new TransactionTemplate(context.getBean(PlatformTransactionManager.class)).execute(status -> {
						jdbc.update("delete from postponement_history where Pos_ID in "
								+ "(select Pos_ID from postponements where Student_ID=?)", student);
						jdbc.update("delete from postponements where Student_ID=?", student);
						jdbc.update("delete from programme_application where Student_ID=?", student);
						jdbc.update("delete from registration where Student_ID=?", student);
						jdbc.update("delete from modules where CRN in (?, ?)", crn, secondCrn);
						jdbc.update("delete from semester where Semester_ID=?", semester);
						jdbc.update("delete from programme where Programme_ID=?", programme);
						jdbc.update("delete from student where Student_ID=?", student);
						jdbc.update("delete from lecturer where Lect_ID=?", lecturer);
						return null;
					});
				}
			} finally {
				context.close();
			}
		}
	}

	private Callable<Boolean> submission(PostponementService service, String student, String module,
			int crn, Path directory) {
		return () -> {
			try {
				service.submitModulePostponement(student, module, crn,
						"test document".getBytes(StandardCharsets.UTF_8), directory);
				return true;
			} catch (IllegalArgumentException duplicate) {
				assertTrue(duplicate.getMessage().contains("pending module postponement"));
				return false;
			}
		};
	}

	private Callable<Boolean> decide(PostponementService service, int id, String lecturer, String decision) {
		return () -> {
			SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
					lecturer, "unused", AuthorityUtils.createAuthorityList("ROLE_LECTURER")));
			try {
				service.decidePostponement(id, lecturer, decision, "Rejected".equals(decision) ? "Test" : null);
				return true;
			} catch (InvalidPostponementStateException conflict) {
				return false;
			} finally {
				SecurityContextHolder.clearContext();
			}
		};
	}

	private void assertExactlyOneSucceeds(Callable<Boolean> first, Callable<Boolean> second) throws Exception {
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);
		try {
			Future<Boolean> a = executor.submit(() -> awaitAndRun(first, ready, start));
			Future<Boolean> b = executor.submit(() -> awaitAndRun(second, ready, start));
			assertTrue(ready.await(15, TimeUnit.SECONDS));
			start.countDown();
			assertTrue(a.get(30, TimeUnit.SECONDS) != b.get(30, TimeUnit.SECONDS));
		} finally {
			start.countDown();
			executor.shutdownNow();
			assertTrue(executor.awaitTermination(15, TimeUnit.SECONDS));
		}
	}

	private boolean awaitAndRun(Callable<Boolean> task, CountDownLatch ready, CountDownLatch start) throws Exception {
		ready.countDown();
		if (!start.await(15, TimeUnit.SECONDS)) {
			throw new IllegalStateException("Concurrent test did not start");
		}
		return task.call();
	}
}
