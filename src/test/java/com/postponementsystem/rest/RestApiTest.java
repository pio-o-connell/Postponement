package com.postponementsystem.rest;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

import java.util.Set;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;
import com.jayway.jsonpath.JsonPath;
import com.postponementsystem.service.PostponementNotificationEvent;
import com.postponementsystem.service.NotificationService;
import com.postponementsystem.service.UserAccountService;
import com.postponementsystem.repository.PaymentDAO;
import com.postponementsystem.domain.Payment;

/**
 * Exercises the REST API through the real Spring MVC stack and the real Spring Security chain
 * (spring-security.xml), the services, the JPA repositories and an in-memory database.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@WebAppConfiguration
@ContextConfiguration({ "classpath:test-repository-context.xml", "classpath:test-rest-context.xml",
		"file:src/main/webapp/WEB-INF/spring-security.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class, DbUnitTestExecutionListener.class })
@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
public class RestApiTest {

	private static final MediaType JSON = MediaType.APPLICATION_JSON;

	@Autowired
	private WebApplicationContext context;
	@Autowired
	private DataSource dataSource;
	@Autowired
	private ApplicationEventPublisher events;
	@Autowired
	private PlatformTransactionManager transactionManager;
	@Autowired
	private PaymentDAO paymentDAO;
	@Autowired
	private UserAccountService userAccountService;

	private MockMvc mvc;

	@Before
	public void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		jdbc.update("delete from postponement_history");
		jdbc.update("delete from programme_application");
		jdbc.update("delete from refunds");
		jdbc.update("delete from payment_attempts");
		jdbc.update("delete from payments");
		jdbc.update("delete from stripe_webhook_events");
		SecurityContextHolder.clearContext();
	}

	private static RequestPostProcessor admin() {
		return user("ADMIN").roles("ADMIN");
	}

	private static RequestPostProcessor student(String id) {
		return user(id).roles("USER");
	}

	private static RequestPostProcessor lecturer(String id) {
		return user(id).roles("LECTURER");
	}

	@Test
	public void activeEnrolmentConstraintAllowsHistoryButRejectsAnotherActiveEnrolment() {
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		String insert = "insert into programme_enrollment (Enrollment_ID, Student_ID, Programme_ID, "
				+ "Programme_Year_ID, Start_Date, Enrollment_Status) values (?, 'R0004444', 'KCMSD', 1, ?, ?)";
		jdbc.update(insert, 8001, java.sql.Date.valueOf("2020-09-01"), "COMPLETED");
		jdbc.update(insert, 8002, java.sql.Date.valueOf("2021-09-01"), "WITHDRAWN");
		org.junit.Assert.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
				() -> jdbc.update(insert, 8003, java.sql.Date.valueOf("2022-09-01"), "ACTIVE"));
		org.junit.Assert.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
				() -> jdbc.update(insert, 8003, java.sql.Date.valueOf("2022-09-01"), "active"));
		org.junit.Assert.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
				() -> jdbc.update("update programme_enrollment set Enrollment_Status = 'ACTIVE' where Enrollment_ID = 8001"));
	}

	@Test
	public void concurrentActiveEnrolmentsCannotBothCommit() throws Exception {
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		var executor = Executors.newFixedThreadPool(2);
		var ready = new CountDownLatch(2);
		var start = new CountDownLatch(1);
		try {
			java.util.function.IntFunction<Boolean> insert = id -> {
				ready.countDown();
				try {
					if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timed out");
					jdbc.update("insert into programme_enrollment (Enrollment_ID, Student_ID, Programme_ID, "
							+ "Programme_Year_ID, Start_Date, Enrollment_Status) "
							+ "values (?, 'R0004444', 'KCLDC', 2, ?, 'ACTIVE')", id,
							java.sql.Date.valueOf(id == 8001 ? "2023-09-01" : "2024-09-01"));
					return true;
				} catch (org.springframework.dao.DataIntegrityViolationException expected) {
					return false;
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					throw new IllegalStateException("Interrupted", e);
				}
			};
			var first = executor.submit(() -> insert.apply(8001));
			var second = executor.submit(() -> insert.apply(8002));
			assertTrue(ready.await(10, TimeUnit.SECONDS));
			start.countDown();
			assertEquals(1, (first.get(20, TimeUnit.SECONDS) ? 1 : 0) + (second.get(20, TimeUnit.SECONDS) ? 1 : 0));
			assertEquals(Integer.valueOf(1), jdbc.queryForObject("select count(*) from programme_enrollment "
					+ "where Student_ID = 'R0004444' and Programme_ID = 'KCLDC' and Enrollment_Status = 'ACTIVE'",
					Integer.class));
		} finally {
			start.countDown();
			executor.shutdownNow();
		}
	}

	@Test
	public void concurrentAdministratorChangesCannotDisableBothAdministrators() throws Exception {
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		jdbc.update("insert into users (USER_ID, USERNAME, PASSWORD, ENABLED) values (105, 'ADMIN2', 'test', true)");
		jdbc.update("insert into user_roles (USER_ROLE_ID, USER_ID, AUTHORITY) values (5, 105, 'ROLE_ADMIN')");
		var executor = Executors.newFixedThreadPool(2);
		var ready = new CountDownLatch(2);
		var start = new CountDownLatch(1);
		try {
			java.util.function.BiFunction<String, Integer, Boolean> disable = (actor, target) -> {
				SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
						actor, "test", AuthorityUtils.createAuthorityList("ROLE_ADMIN")));
				try {
					ready.countDown();
					if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timed out");
					userAccountService.updateUser(target, target == 104 ? "ADMIN" : "ADMIN2", null, false,
							List.of("ROLE_ADMIN"));
					return true;
				} catch (IllegalArgumentException expected) {
					return false;
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					throw new IllegalStateException("Interrupted", e);
				} finally {
					SecurityContextHolder.clearContext();
				}
			};
			var first = executor.submit(() -> disable.apply("ADMIN", 105));
			var second = executor.submit(() -> disable.apply("ADMIN2", 104));
			assertTrue(ready.await(10, TimeUnit.SECONDS));
			start.countDown();
			assertEquals(1, (first.get(20, TimeUnit.SECONDS) ? 1 : 0) + (second.get(20, TimeUnit.SECONDS) ? 1 : 0));
			assertEquals(Integer.valueOf(1), jdbc.queryForObject("select count(*) from users u join user_roles r "
					+ "on u.USER_ID = r.USER_ID where u.ENABLED = true and r.AUTHORITY = 'ROLE_ADMIN'", Integer.class));
		} finally {
			start.countDown();
			executor.shutdownNow();
		}
	}

	@Test
	public void accountChangesFailWhenAdministratorGuardIsMissing() {
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		jdbc.update("delete from administrator_change_guard where guard_id = 1");
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
				"ADMIN", "test", AuthorityUtils.createAuthorityList("ROLE_ADMIN")));
		try {
			org.junit.Assert.assertThrows(IllegalStateException.class,
					() -> userAccountService.createUser("new-admin", "secret123", true, List.of("ROLE_ADMIN")));
			assertEquals(Integer.valueOf(0), jdbc.queryForObject(
					"select count(*) from users where USERNAME = 'new-admin'", Integer.class));
		} finally {
			jdbc.update("insert into administrator_change_guard (guard_id, revision) values (1, false)");
			SecurityContextHolder.clearContext();
		}
	}

	/** Creates a module postponement for Bill (R0004444, module CRN 24248 taught by L001) as administrator. */
	private int createBillsPostponement() throws Exception {
		String body = mvc.perform(post("/api/postponements").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"type\":\"MODULE\",\"studentId\":\"R0004444\",\"crn\":24248,\"reason\":\"Illness\"}"))
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", startsWith("/api/postponements/")))
				.andReturn().getResponse().getContentAsString();
		int id = JsonPath.read(body, "$.ids[0]");
		Payment payment = paymentDAO.findByApplication("MODULE", id);
		paymentDAO.markPaymentSucceeded(payment, "pi_test_" + id);
		return id;
	}

	// ----- Authentication and authorisation -----

	@Test
	public void unauthenticatedRequestsGetA401NotARedirect() throws Exception {
		mvc.perform(get("/api/postponements/mine")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/students")).andExpect(status().isUnauthorized());
	}

	@Test
	public void webhookIsDeniedEvenForAuthenticatedAdministrators() throws Exception {
		mvc.perform(post("/webhooks/stripe").with(admin()).with(csrf()).contentType(JSON).content("{}"))
				.andExpect(status().isForbidden());
	}

	@Test
	public void refundReconciliationRequiresAdminAndCsrf() throws Exception {
		String endpoint = "/api/payments/1/refunds/1/reconcile";
		mvc.perform(post(endpoint).with(csrf())).andExpect(status().isUnauthorized());
		mvc.perform(post(endpoint).with(student("R0004444")).with(csrf())).andExpect(status().isForbidden());
		mvc.perform(post(endpoint).with(lecturer("L001")).with(csrf())).andExpect(status().isForbidden());
		mvc.perform(post(endpoint).with(admin())).andExpect(status().isForbidden());
		mvc.perform(post(endpoint).with(admin()).with(csrf())).andExpect(status().isBadRequest());
	}

	@Test
	public void checkoutReconciliationRequiresAdminAndCsrf() throws Exception {
		String endpoint = "/api/payments/1/attempts/1/reconcile";
		mvc.perform(post(endpoint).with(csrf())).andExpect(status().isUnauthorized());
		mvc.perform(post(endpoint).with(student("R0004444")).with(csrf())).andExpect(status().isForbidden());
		mvc.perform(post(endpoint).with(lecturer("L001")).with(csrf())).andExpect(status().isForbidden());
		mvc.perform(post(endpoint).with(admin())).andExpect(status().isForbidden());
		mvc.perform(post(endpoint).with(admin()).with(csrf())).andExpect(status().isBadRequest());
	}

	@Test
	public void notificationResolutionRequiresAdminAndCsrf() throws Exception {
		String endpoint = "/api/payments/1/notification/resolve";
		mvc.perform(post(endpoint).with(csrf()).param("resolution", "FAILED")).andExpect(status().isUnauthorized());
		mvc.perform(post(endpoint).with(student("R0004444")).with(csrf()).param("resolution", "FAILED"))
				.andExpect(status().isForbidden());
		mvc.perform(post(endpoint).with(admin()).param("resolution", "FAILED")).andExpect(status().isForbidden());
		mvc.perform(post(endpoint).with(admin()).with(csrf()).param("resolution", "FAILED"))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void notificationStreamsOnlyReceiveTheirCommittedEvents() throws Exception {
		mvc.perform(get("/notifications/stream")).andExpect(status().isUnauthorized());
		int id = createBillsPostponement();
		NotificationService notifications = context.getBean(NotificationService.class);
		int connectionsBefore = notifications.getConnectionCount();
		MvcResult first = mvc.perform(get("/notifications/stream").with(student("R0004444")))
				.andExpect(status().isOk()).andExpect(request().asyncStarted()).andReturn();
		MvcResult second = mvc.perform(get("/notifications/stream").with(student("R0004444")))
				.andExpect(status().isOk()).andExpect(request().asyncStarted()).andReturn();
		MvcResult other = mvc.perform(get("/notifications/stream").with(student("R0020934")))
				.andExpect(status().isOk()).andExpect(request().asyncStarted()).andReturn();
		try {
			TransactionTemplate transaction = new TransactionTemplate(transactionManager);
			transaction.execute(status -> {
				events.publishEvent(new PostponementNotificationEvent(this, "application-status-changed",
						1, "R0004444", "APPROVED", "rollback-marker", Set.of("R0004444"), Set.of()));
				status.setRollbackOnly();
				return null;
			});
			assertFalse(first.getResponse().getContentAsString().contains("rollback-marker"));
			mvc.perform(put("/api/postponements/" + id + "/decision").with(lecturer("L001")).with(csrf())
					.contentType(JSON).content("{\"decision\":\"APPROVED\"}"))
					.andExpect(status().isOk());
			long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
			while ((!first.getResponse().getContentAsString().contains("was approved")
					|| !second.getResponse().getContentAsString().contains("was approved"))
					&& System.nanoTime() < deadline) {
				Thread.sleep(10);
			}
			assertTrue(first.getResponse().getContentAsString().contains("was approved"));
			assertTrue(second.getResponse().getContentAsString().contains("was approved"));
			assertFalse(other.getResponse().getContentAsString().contains("was approved"));
		} finally {
			first.getRequest().getAsyncContext().complete();
			second.getRequest().getAsyncContext().complete();
			other.getRequest().getAsyncContext().complete();
		}
		assertEquals(connectionsBefore, notifications.getConnectionCount());
	}

	@Test
	public void eachRoleOnlyReachesItsOwnEndpoints() throws Exception {
		mvc.perform(get("/api/postponements").with(student("R0004444"))).andExpect(status().isForbidden());
		mvc.perform(get("/api/postponements").with(lecturer("L001"))).andExpect(status().isForbidden());
		mvc.perform(get("/api/postponements").with(admin())).andExpect(status().isOk());

		mvc.perform(get("/api/postponements/mine").with(lecturer("L001"))).andExpect(status().isForbidden());
		mvc.perform(get("/api/postponements/pending").with(student("R0004444"))).andExpect(status().isForbidden());
		mvc.perform(get("/api/students").with(lecturer("L001"))).andExpect(status().isForbidden());
		mvc.perform(get("/api/modules").with(student("R0004444"))).andExpect(status().isForbidden());
		mvc.perform(get("/api/unknown").with(admin())).andExpect(status().isForbidden());
	}

	@Test
	public void changesWithoutACsrfTokenAreRefused() throws Exception {
		mvc.perform(post("/api/postponements").with(admin()).contentType(JSON)
				.content("{\"type\":\"MODULE\",\"studentId\":\"R0004444\",\"crn\":24248,\"reason\":\"Illness\"}"))
				.andExpect(status().isForbidden());
	}

	// ----- Postponement workflow -----

	@Test
	public void studentSeesTheirApplicationAndOtherStudentsDoNot() throws Exception {
		int id = createBillsPostponement();

		mvc.perform(get("/api/postponements/mine").with(student("R0004444")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].id", is(id)))
				.andExpect(jsonPath("$[0].status", is("PENDING")))
				.andExpect(jsonPath("$[0].studentName", is("Bill O'donoghue")))
				.andExpect(jsonPath("$[0].moduleName", is("Cloud Application Frameworks")))
				.andExpect(jsonPath("$[0].lecturerId", is("L001")))
				.andExpect(jsonPath("$[0].lecturerName", is("Mary Griffin")))
				.andExpect(jsonPath("$[0].submittedAt").exists());

		mvc.perform(get("/api/postponements/mine").with(student("R0020934")))
				.andExpect(status().isOk()).andExpect(jsonPath("$", empty()));
		mvc.perform(get("/api/postponements/" + id).with(student("R0004444"))).andExpect(status().isOk());
		mvc.perform(get("/api/postponements/" + id).with(student("R0020934"))).andExpect(status().isForbidden());
		mvc.perform(get("/api/postponements/" + id + "/history").with(student("R0004444")))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].eventType", is("CREATED_BY_ADMIN")));
	}

	@Test
	public void assignedLecturerListsAndDecidesPendingApplications() throws Exception {
		int id = createBillsPostponement();

		mvc.perform(get("/api/postponements/pending").with(lecturer("L001")))
				.andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
		mvc.perform(get("/api/postponements/pending").with(lecturer("L002")))
				.andExpect(status().isOk()).andExpect(jsonPath("$", empty()));

		mvc.perform(put("/api/postponements/" + id + "/decision").with(lecturer("L001")).with(csrf())
				.contentType(JSON).content("{\"decision\":\"APPROVED\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status", is("APPROVED")))
				.andExpect(jsonPath("$.decisionLecturerId", is("L001")))
				.andExpect(jsonPath("$.decisionAt").exists());

		mvc.perform(get("/api/postponements/pending").with(lecturer("L001")))
				.andExpect(jsonPath("$", empty()));
		mvc.perform(get("/api/postponements/processed").with(lecturer("L001")))
				.andExpect(jsonPath("$", hasSize(1)));

		// A decided application cannot be decided again.
		mvc.perform(put("/api/postponements/" + id + "/decision").with(lecturer("L001")).with(csrf())
				.contentType(JSON).content("{\"decision\":\"REJECTED\",\"rejectionReason\":\"Too late\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status", is(409)))
				.andExpect(jsonPath("$.message", containsString("no longer pending")));
	}

	@Test
	public void rejectionNeedsAReasonAndOnlyTheAssignedLecturerMayDecide() throws Exception {
		int id = createBillsPostponement();

		mvc.perform(put("/api/postponements/" + id + "/decision").with(lecturer("L001")).with(csrf())
				.contentType(JSON).content("{\"decision\":\"REJECTED\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status", is(400)))
				.andExpect(jsonPath("$.fieldErrors[0].message", containsString("reason is required")));
		mvc.perform(put("/api/postponements/" + id + "/decision").with(lecturer("L001")).with(csrf())
				.contentType(JSON).content("{\"decision\":\"MAYBE\"}"))
				.andExpect(status().isBadRequest());
		mvc.perform(put("/api/postponements/" + id + "/decision").with(lecturer("L002")).with(csrf())
				.contentType(JSON).content("{\"decision\":\"APPROVED\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message", containsString("not authorised")));
		mvc.perform(put("/api/postponements/" + id + "/decision").with(student("R0004444")).with(csrf())
				.contentType(JSON).content("{\"decision\":\"APPROVED\"}"))
				.andExpect(status().isForbidden());

		mvc.perform(put("/api/postponements/" + id + "/decision").with(lecturer("L001")).with(csrf())
				.contentType(JSON).content("{\"decision\":\"REJECTED\",\"rejectionReason\":\"No evidence\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status", is("REJECTED")))
				.andExpect(jsonPath("$.rejectionReason", is("No evidence")));
	}

	@Test
	public void studentWithdrawsAndAdministratorArchivesAndRestores() throws Exception {
		int id = createBillsPostponement();

		mvc.perform(post("/api/postponements/" + id + "/withdrawal").with(student("R0020934")).with(csrf()))
				.andExpect(status().isForbidden());
		mvc.perform(post("/api/postponements/" + id + "/withdrawal").with(student("R0004444")).with(csrf()))
				.andExpect(status().isOk()).andExpect(jsonPath("$.status", is("WITHDRAWN")));
		mvc.perform(post("/api/postponements/" + id + "/withdrawal").with(student("R0004444")).with(csrf()))
				.andExpect(status().isConflict());

		mvc.perform(delete("/api/postponements/" + id).param("reason", "Entered in error").with(admin()).with(csrf()))
				.andExpect(status().isNoContent());
		mvc.perform(get("/api/postponements").with(admin())).andExpect(jsonPath("$", empty()));
		mvc.perform(get("/api/postponements").param("archived", "true").with(admin()))
				.andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].archived", is(true)));

		mvc.perform(post("/api/postponements/" + id + "/restore").with(admin()).with(csrf()))
				.andExpect(status().isOk()).andExpect(jsonPath("$.archived", is(false)));
		mvc.perform(get("/api/postponements/" + id + "/history").with(admin()))
				.andExpect(jsonPath("$[*].eventType",
						hasItems("CREATED_BY_ADMIN", "WITHDRAWN", "ARCHIVED", "RESTORED")));
	}

	@Test
	public void administratorCorrectsAndReassignsAnApplication() throws Exception {
		int id = createBillsPostponement();

		mvc.perform(put("/api/postponements/" + id + "/lecturer").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"lecturerId\":\"L003\",\"reason\":\"L001 is on leave\"}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.lecturerId", is("L003")));
		mvc.perform(put("/api/postponements/" + id + "/lecturer").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"lecturerId\":\"NOPE\",\"reason\":\"x\"}"))
				.andExpect(status().isBadRequest());
		mvc.perform(put("/api/postponements/" + id).with(admin()).with(csrf()).contentType(JSON)
				.content("{\"status\":\"APPROVED\",\"correctionReason\":\"Confirmed by phone\"}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.status", is("APPROVED")));
		mvc.perform(put("/api/postponements/" + id).with(admin()).with(csrf()).contentType(JSON)
				.content("{\"status\":\"REJECTED\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void administrativeCreationValidatesTheRequestAndTheRegistration() throws Exception {
		mvc.perform(post("/api/postponements").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"type\":\"MODULE\",\"studentId\":\"R0004444\",\"reason\":\"\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors", hasSize(2)));
		// The student is not registered for this module.
		mvc.perform(post("/api/postponements").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"type\":\"MODULE\",\"studentId\":\"R0004444\",\"crn\":23317,\"reason\":\"Illness\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message", containsString("not registered")));
		mvc.perform(post("/api/postponements").with(admin()).with(csrf()).contentType(JSON).content("{not json"))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void programmeApplicationGroupsTheModuleRecords() throws Exception {
		String body = mvc.perform(post("/api/postponements").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"type\":\"PROGRAMME\",\"studentId\":\"R0020934\",\"reason\":\"Moving abroad\"}"))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		int firstId = JsonPath.read(body, "$.ids[0]");

		String mine = mvc.perform(get("/api/programme-applications/mine").with(student("R0020934")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].programmeId", is("KCLDC_Y4")))
				.andExpect(jsonPath("$[0].coordinatorId", is("L002")))
				.andExpect(jsonPath("$[0].overallStatus", is("Pending")))
				.andExpect(jsonPath("$[0].modules", hasSize(2)))
				.andReturn().getResponse().getContentAsString();
		int groupId = JsonPath.read(mine, "$[0].groupId");

		mvc.perform(get("/api/programme-applications/coordinated").with(lecturer("L002")))
				.andExpect(jsonPath("$", hasSize(1)));
		mvc.perform(get("/api/programme-applications/coordinated").with(lecturer("L001")))
				.andExpect(jsonPath("$", empty()));
		mvc.perform(get("/api/programme-applications/" + groupId).with(student("R0004444")))
				.andExpect(status().isForbidden());

		// Module records of a programme application are withdrawn through the application.
		mvc.perform(post("/api/postponements/" + firstId + "/withdrawal").with(student("R0020934")).with(csrf()))
				.andExpect(status().isConflict());
		mvc.perform(post("/api/programme-applications/" + groupId + "/withdrawal").with(student("R0020934"))
				.with(csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.overallStatus", is("Withdrawn")));

		mvc.perform(put("/api/programme-applications/" + groupId + "/coordinator").with(admin()).with(csrf())
				.contentType(JSON).content("{\"lecturerId\":\"L003\",\"reason\":\"Cover\"}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.coordinatorId", is("L003")));
	}

	// ----- Reference data -----

	@Test
	public void studentsCanBeCreatedReadUpdatedAndDeleted() throws Exception {
		mvc.perform(get("/api/students").with(admin()))
				.andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].studentId", is("R0004444")));
		mvc.perform(get("/api/students/R9999999").with(admin())).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status", is(404)));

		String body = "{\"studentId\":\"R0030001\",\"firstName\":\"Anna\",\"lastName\":\"Kelly\","
				+ "\"email\":\"annakelly@myCIT.ie\"}";
		mvc.perform(post("/api/students").with(admin()).with(csrf()).contentType(JSON).content(body))
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", is("/api/students/R0030001")))
				.andExpect(jsonPath("$.lastName", is("Kelly")));
		mvc.perform(post("/api/students").with(admin()).with(csrf()).contentType(JSON).content(body))
				.andExpect(status().isConflict());
		mvc.perform(post("/api/students").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"studentId\":\"X\",\"firstName\":\"\",\"lastName\":\"Kelly\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors", hasSize(3)));

		mvc.perform(put("/api/students/R0030001").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"studentId\":\"R0030001\",\"firstName\":\"Anna\",\"lastName\":\"Walsh\","
						+ "\"email\":\"annawalsh@myCIT.ie\"}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.lastName", is("Walsh")));
		mvc.perform(delete("/api/students/R0030001").with(admin()).with(csrf())).andExpect(status().isNoContent());
		mvc.perform(get("/api/students/R0030001").with(admin())).andExpect(status().isNotFound());
	}

	@Test
	public void deletingAReferencedStudentArchivesItInstead() throws Exception {
		createBillsPostponement();

		mvc.perform(delete("/api/students/R0004444").with(admin()).with(csrf()))
				.andExpect(status().isOk()).andExpect(jsonPath("$.archived", is(true)));
		mvc.perform(get("/api/students").with(admin())).andExpect(jsonPath("$", hasSize(1)));
		mvc.perform(get("/api/students").param("archived", "true").with(admin()))
				.andExpect(jsonPath("$[0].studentId", is("R0004444"))).andExpect(jsonPath("$[0].archived", is(true)));
		mvc.perform(post("/api/students/R0004444/restore").with(admin()).with(csrf()))
				.andExpect(status().isOk()).andExpect(jsonPath("$.archived", is(false)));
	}

	@Test
	public void lecturersAndModulesAreManagedByAdministrators() throws Exception {
		mvc.perform(get("/api/lecturers").with(admin())).andExpect(jsonPath("$", hasSize(3)));
		mvc.perform(post("/api/lecturers").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"lecturerId\":\"L004\",\"firstName\":\"Sean\",\"lastName\":\"Byrne\","
						+ "\"email\":\"seanbyrne@myCIT.ie\"}"))
				.andExpect(status().isCreated());
		mvc.perform(delete("/api/lecturers/L003").with(admin()).with(csrf())).andExpect(status().isNoContent());

		mvc.perform(post("/api/modules").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"programmeCode\":\"KCLDC\",\"yearNumber\":4,\"moduleCode\":\"COMP8038\","
						+ "\"academicYear\":\"2026/27\",\"semesterNumber\":2,\"crn\":99001,\"lecturerId\":\"L004\"}"))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.lecturerId", is("L004")));
		mvc.perform(put("/api/modules/99001").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"lecturerId\":\"\",\"academicYear\":\"2026/27\",\"semesterNumber\":1}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.semesterNumber", is(1)))
				.andExpect(jsonPath("$.lecturerId").doesNotExist());
		mvc.perform(delete("/api/modules/99001").with(admin()).with(csrf())).andExpect(status().isNoContent());
		mvc.perform(get("/api/modules/99001").with(admin())).andExpect(status().isNotFound());
	}

	@Test
	public void programmesAreCreatedWithTheirYearRecords() throws Exception {
		mvc.perform(post("/api/programmes").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"programmeCode\":\"BSCMX\",\"programmeName\":\"Mixed\",\"numYears\":2,"
						+ "\"coordinatorId\":\"L003\"}"))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.programmeCode", is("BSCMX")))
				.andExpect(jsonPath("$.numYears", is(2)));
		mvc.perform(post("/api/programmes").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"programmeCode\":\"BSCM\",\"programmeName\":\"X\",\"numYears\":9,\"coordinatorId\":\"L\"}"))
				.andExpect(status().isBadRequest());
		mvc.perform(put("/api/programmes/BSCMX").with(admin()).with(csrf()).contentType(JSON)
				.content("{\"programmeName\":\"Mixed\",\"numYears\":2,\"coordinatorId\":\"L001\"}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.coordinatorId", is("L001")));
		mvc.perform(delete("/api/programmes/BSCMX").with(admin()).with(csrf())).andExpect(status().isNoContent());
		mvc.perform(get("/api/programmes/BSCMX").with(admin())).andExpect(status().isNotFound());
	}
}
