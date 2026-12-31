package com.postponementsystem.context;

import static org.junit.Assert.assertEquals;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.Assume;
import org.junit.Test;

/** Opt-in test: POSTPONEMENT_MYSQL_TEST_URL must point to a disposable reset database. */
public class MySQLConcurrencyTest {

	@Test
	public void repeatableReadSessionsAllowOnlyOnePendingSubmission() throws Exception {
		String url = System.getenv("POSTPONEMENT_MYSQL_TEST_URL");
		Assume.assumeTrue("Set POSTPONEMENT_MYSQL_TEST_URL only for a disposable MySQL database",
				url != null && !url.isBlank());

		String studentId = "MY" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
		try (Connection setup = DriverManager.getConnection(url);
				PreparedStatement insertStudent = setup.prepareStatement(
						"insert into student (Student_ID, Firstname, Surname) values (?, 'Concurrent', 'Test')")) {
			insertStudent.setString(1, studentId);
			insertStudent.executeUpdate();
		}

		ExecutorService executor = Executors.newFixedThreadPool(2);
		CountDownLatch snapshotsReady = new CountDownLatch(2);
		try {
			Callable<Boolean> insert = () -> {
				try (Connection connection = DriverManager.getConnection(url)) {
					connection.setAutoCommit(false);
					connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
					try (PreparedStatement snapshot = connection.prepareStatement(
							"select count(*) from postponements where Student_ID=?")) {
						snapshot.setString(1, studentId);
						snapshot.executeQuery().close();
					}
					snapshotsReady.countDown();
					if (!snapshotsReady.await(15, TimeUnit.SECONDS)) {
						throw new IllegalStateException("Concurrent snapshots were not established");
					}
					try (PreparedStatement submit = connection.prepareStatement(
							"insert into postponements (Student_ID, Lect_ID, Programme_ID, Module_ID) "
									+ "values (?, 'L001', 'CR_KCCMP_8', 'COMP8062')")) {
						submit.setString(1, studentId);
						submit.executeUpdate();
						connection.commit();
						return true;
					} catch (SQLException conflict) {
						connection.rollback();
						if (conflict.getErrorCode() == 1062 || "23000".equals(conflict.getSQLState())) {
							return false;
						}
						throw conflict;
					}
				}
			};

			Future<Boolean> first = executor.submit(insert);
			Future<Boolean> second = executor.submit(insert);
			int successful = (first.get(30, TimeUnit.SECONDS) ? 1 : 0)
					+ (second.get(30, TimeUnit.SECONDS) ? 1 : 0);
			assertEquals("Exactly one concurrent pending submission should succeed", 1, successful);
		} finally {
			executor.shutdownNow();
			try (Connection cleanup = DriverManager.getConnection(url);
					PreparedStatement deleteApplications = cleanup.prepareStatement(
							"delete from postponements where Student_ID=?");
					PreparedStatement deleteStudent = cleanup.prepareStatement(
							"delete from student where Student_ID=?")) {
				deleteApplications.setString(1, studentId);
				deleteApplications.executeUpdate();
				deleteStudent.setString(1, studentId);
				deleteStudent.executeUpdate();
			}
		}
	}
}
