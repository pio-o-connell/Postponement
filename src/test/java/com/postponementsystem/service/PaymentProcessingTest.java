package com.postponementsystem.service;

import static org.junit.Assert.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Date;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.Test;
import org.junit.Before;
import org.junit.After;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.postponementsystem.controllers.PaymentController;
import com.postponementsystem.controllers.rest.PaymentRestController;
import com.postponementsystem.domain.Payment;
import com.postponementsystem.domain.PaymentAttempt;
import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.domain.LecturerNotification;
import com.postponementsystem.domain.Mail;
import com.postponementsystem.domain.Refund;
import com.postponementsystem.repository.PaymentDAO;
import com.postponementsystem.repository.PostponementDAO;
import com.stripe.Stripe;
import com.stripe.model.Event;
import com.stripe.net.ApiResource;
import com.stripe.model.checkout.Session;
import javax.sql.DataSource;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration("classpath:test-repository-context.xml")
public class PaymentProcessingTest {
	@Autowired private PaymentDAO payments;
	@Autowired private PaymentService service;
	@Autowired private StripeGateway gateway;
	@Autowired private PostponementDAO postponements;
	@Autowired private PostponementService postponementService;
	@Autowired private DataSource dataSource;

	@Before
	public void prepareApplicationOwner() {
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		if (jdbc.queryForObject("select count(*) from student where Student_ID = 'student'", Integer.class) == 0) {
			jdbc.update("insert into student (Student_ID, Firstname, Surname) values ('student', 'Test', 'Student')");
		}
	}

	@After
	public void clearAuthentication() {
		SecurityContextHolder.clearContext();
	}

	private void authenticateRefundAdministrator() {
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		if (jdbc.queryForObject("select count(*) from users where USERNAME = 'refund-admin'", Integer.class) == 0) {
			jdbc.update("insert into users (USER_ID, USERNAME, PASSWORD, ENABLED) values (987654, 'refund-admin', 'test', true)");
			jdbc.update("insert into user_roles (USER_ROLE_ID, USER_ID, AUTHORITY) values (987654, 987654, 'ROLE_ADMIN')");
		}
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
				"refund-admin", "test", AuthorityUtils.createAuthorityList("ROLE_ADMIN")));
	}

	private Payment payment() {
		int id = postponements.createPostponementGetId("student", "lecturer", "PAYTEST", "TEST");
		return payments.createObligation("MODULE", id, "student", 5000);
	}

	private Event event(String id, String type, String object) {
		String json = "{\"id\":\"" + id + "\",\"object\":\"event\",\"api_version\":\""
				+ Stripe.API_VERSION + "\",\"type\":\"" + type + "\",\"data\":{\"object\":" + object + "}}";
		return ApiResource.GSON.fromJson(json, Event.class);
	}

	private String session(Payment payment, String id, String status, long amount) {
		return "{\"id\":\"" + id + "\",\"object\":\"checkout.session\",\"status\":\"complete\",\"payment_status\":\"" + status
				+ "\",\"currency\":\"eur\",\"amount_total\":" + amount + ",\"payment_intent\":\"pi_" + id
				+ "\",\"metadata\":{\"payment_id\":\"" + payment.getPaymentId()
				+ "\",\"application_id\":\"" + payment.getApplicationId()
				+ "\",\"application_type\":\"" + payment.getApplicationType() + "\",\"student_id\":\"student\"}}";
	}

	private Session stripeSession(Payment payment, String id, String status, long amount) {
		return ApiResource.GSON.fromJson(session(payment, id, status, amount), Session.class);
	}

	private com.stripe.model.Refund stripeRefund(Payment payment, Refund refund, String status, long amount,
			String localId) {
		String json = "{\"id\":\"re_test_" + refund.getRefundId() + "\",\"object\":\"refund\","
				+ "\"payment_intent\":\"" + payment.getStripePaymentIntentId() + "\",\"amount\":" + amount
				+ ",\"currency\":\"eur\",\"status\":\"" + status
				+ "\",\"metadata\":{\"local_refund_id\":\"" + localId + "\"}}";
		return ApiResource.GSON.fromJson(json, com.stripe.model.Refund.class);
	}

	private PaymentAttempt attempt(Payment payment) {
		PaymentAttempt attempt = payments.reserveAttempt(payment.getPaymentId());
		payments.attachSession(attempt.getAttemptId(), "cs_return_" + attempt.getAttemptId());
		return payments.findAttemptBySessionId("cs_return_" + attempt.getAttemptId());
	}

	@Test
	public void paymentOwnershipUsesStudentIdentityDatabaseComparison() {
		Payment payment = payment();
		PaymentAttempt attempt = attempt(payment);
		assertEquals(payment.getPaymentId(), service.getForStudent(payment.getPaymentId(), "STUDENT").getPaymentId());
		assertTrue(service.listForStudent("STUDENT").stream().anyMatch(p -> p.getPaymentId() == payment.getPaymentId()));
		assertTrue(service.listForStudent("other").isEmpty());
		assertThrows(AccessDeniedException.class, () -> service.getForStudent(payment.getPaymentId(), "other"));
		PaymentController mvc = notificationController(new Mail());
		assertEquals("paymentDetails", mvc.details("MODULE", payment.getApplicationId(), () -> "STUDENT",
				new org.springframework.ui.ModelMap()));
		assertThrows(AccessDeniedException.class, () -> mvc.details("MODULE", payment.getApplicationId(),
				() -> "other", new org.springframework.ui.ModelMap()));
		PaymentRestController rest = new PaymentRestController();
		ReflectionTestUtils.setField(rest, "paymentService", service);
		assertTrue(rest.mine(() -> "STUDENT").stream().anyMatch(p -> p.getPaymentId() == payment.getPaymentId()));
		assertTrue(rest.mine(() -> "other").isEmpty());
		withGateway(new SessionGateway(stripeSession(payment, attempt.getStripeSessionId(), "paid", 5000)), () ->
				assertTrue(service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "STUDENT",
						attempt.getStripeSessionId())));
	}

	@Test
	public void administratorCanResolveAnInterruptedNotificationWithoutResending() {
		Payment payment = payment();
		payments.markPaymentSucceeded(payment, "pi_notification_" + payment.getPaymentId());
		assertTrue(payments.claimLecturerNotification(payment.getPaymentId()));
		assertThrows(AccessDeniedException.class,
				() -> service.resolveLecturerNotification(payment.getPaymentId(), Payment.NOTIFICATION_SENT, true));
		authenticateRefundAdministrator();
		assertThrows(IllegalArgumentException.class,
				() -> service.resolveLecturerNotification(payment.getPaymentId(), Payment.NOTIFICATION_SENT, false));
		assertThrows(IllegalArgumentException.class,
				() -> service.resolveLecturerNotification(payment.getPaymentId(), "PENDING", true));
		assertEquals(Payment.NOTIFICATION_CLAIMED,
				payments.findById(payment.getPaymentId()).getLecturerNotificationStatus());
		service.resolveLecturerNotification(payment.getPaymentId(), Payment.NOTIFICATION_FAILED, true);
		assertEquals(Payment.NOTIFICATION_FAILED,
				payments.findById(payment.getPaymentId()).getLecturerNotificationStatus());
		assertFalse(payments.claimLecturerNotification(payment.getPaymentId()));
		assertThrows(IllegalStateException.class,
				() -> service.resolveLecturerNotification(payment.getPaymentId(), Payment.NOTIFICATION_SENT, true));
		Payment delivered = payment();
		payments.markPaymentSucceeded(delivered, "pi_notification_" + delivered.getPaymentId());
		assertTrue(payments.claimLecturerNotification(delivered.getPaymentId()));
		service.resolveLecturerNotification(delivered.getPaymentId(), Payment.NOTIFICATION_SENT, true);
		assertEquals(Payment.NOTIFICATION_SENT,
				payments.findById(delivered.getPaymentId()).getLecturerNotificationStatus());
		assertFalse(payments.claimLecturerNotification(delivered.getPaymentId()));
	}

	@Test
	public void administratorCanReconcileRecordedCheckoutWithoutBrowserReturn() {
		Payment payment = payment();
		PaymentAttempt attempt = attempt(payment);
		assertThrows(AccessDeniedException.class,
				() -> service.reconcileCheckout(payment.getPaymentId(), attempt.getAttemptId()));
		authenticateRefundAdministrator();
		withGateway(new SessionGateway(stripeSession(payment, attempt.getStripeSessionId(), "unpaid", 5000)), () -> {
			assertFalse(service.reconcileCheckout(payment.getPaymentId(), attempt.getAttemptId()));
			assertFalse(payments.findById(payment.getPaymentId()).isSucceeded());
		});
		withGateway(new SessionGateway(stripeSession(payment, attempt.getStripeSessionId(), "paid", 5000)), () -> {
			assertThrows(IllegalArgumentException.class,
					() -> service.reconcileCheckout(payment.getPaymentId() + 1000000, attempt.getAttemptId()));
			assertThrows(IllegalArgumentException.class,
					() -> service.reconcileCheckout(payment.getPaymentId(), attempt.getAttemptId() + 1000000));
			PaymentController mvc = notificationController(new Mail());
			var flash = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
			assertEquals("redirect:/admin/payments/" + payment.getPaymentId(),
					mvc.reconcileCheckout(payment.getPaymentId(), attempt.getAttemptId(), flash));
			assertEquals("Payment confirmed with Stripe. Check lecturer notification status separately.",
					flash.getFlashAttributes().get("message"));
			PaymentRestController rest = new PaymentRestController();
			ReflectionTestUtils.setField(rest, "paymentService", service);
			assertEquals(java.util.Map.of("verified", true),
					rest.reconcileCheckout(payment.getPaymentId(), attempt.getAttemptId()).getBody());
			assertTrue(payments.findById(payment.getPaymentId()).isSucceeded());
		});
	}

	@Test
	public void checkoutReconciliationRejectsUnknownOrMismatchedSessions() {
		Payment payment = payment();
		PaymentAttempt pending = payments.reserveAttempt(payment.getPaymentId());
		authenticateRefundAdministrator();
		assertThrows(IllegalStateException.class,
				() -> service.reconcileCheckout(payment.getPaymentId(), pending.getAttemptId()));
		payments.attachSession(pending.getAttemptId(), "cs_reconcile_" + pending.getAttemptId());
		String id = "cs_reconcile_" + pending.getAttemptId();
		withGateway(new SessionGateway(stripeSession(payment, "cs_other", "paid", 5000)), () ->
				assertThrows(IllegalArgumentException.class,
						() -> service.reconcileCheckout(payment.getPaymentId(), pending.getAttemptId())));
		withGateway(new SessionGateway(stripeSession(payment, id, "paid", 10000)), () ->
				assertThrows(IllegalArgumentException.class,
						() -> service.reconcileCheckout(payment.getPaymentId(), pending.getAttemptId())));
		assertFalse(payments.findById(payment.getPaymentId()).isSucceeded());
	}

	private class SessionGateway implements StripeGateway {
		private final Session session;
		private int retrieved;
		SessionGateway(Session session) { this.session = session; }
		@Override public Session retrieveSession(String id) { retrieved++; return session; }
		@Override public CheckoutSessionResult createCheckoutSession(Payment p, String s, String c, String key) {
			return new CheckoutSessionResult("cs_new_" + p.getPaymentId(), null, "https://checkout.stripe.test/new");
		}
		@Override public CheckoutSessionResult retrieveCheckoutSession(String id) { throw new UnsupportedOperationException(); }
		@Override public Event constructWebhookEvent(String payload, String signature) { throw new UnsupportedOperationException(); }
		@Override public String createRefund(Payment p, long amount, String reason, long id) { throw new UnsupportedOperationException(); }
		@Override public com.stripe.model.Refund retrieveRefund(String id) { throw new UnsupportedOperationException(); }
	}

	private void withGateway(StripeGateway replacement, Runnable test) {
		PaymentServiceImpl target = AopTestUtils.getTargetObject(service);
		ReflectionTestUtils.setField(target, "stripeGateway", replacement);
		try {
			test.run();
		} finally {
			ReflectionTestUtils.setField(target, "stripeGateway", gateway);
		}
	}

	private Payment programmePayment() {
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		jdbc.update("insert into programme_application (Student_ID, Programme_ID, Submitted_At) values "
				+ "('student', 'PAYTEST', CURRENT_TIMESTAMP)");
		long id = jdbc.queryForObject("select max(Group_ID) from programme_application where Student_ID = 'student'", Long.class);
		return payments.createObligation("PROGRAMME", id, "student", 10000);
	}

	private PaymentController notificationController(Mail mail) {
		PaymentController controller = new PaymentController();
		ReflectionTestUtils.setField(controller, "paymentService", service);
		ReflectionTestUtils.setField(controller, "paymentDAO", payments);
		ReflectionTestUtils.setField(controller, "postponementDAO", postponements);
		ReflectionTestUtils.setField(controller, "environment",
				new MockEnvironment().withProperty("APP_BASE_URL", "https://example.test"));
		ReflectionTestUtils.setField(controller, "mail", mail);
		PostponementService notificationService = (PostponementService) java.lang.reflect.Proxy.newProxyInstance(
				PostponementService.class.getClassLoader(), new Class<?>[] { PostponementService.class },
				(proxy, method, args) -> {
					if ("listLecturerNotifications".equals(method.getName())) {
						if (((java.util.Collection<?>) args[0]).isEmpty()) return Collections.emptyList();
						return Arrays.asList(
								new LecturerNotification(new Lecturer("L001", "A", "B", "a@example.test"),
										"student", "Test Student", "MODULE", "PAYTEST", new Date()),
								new LecturerNotification(new Lecturer("L002", "C", "D", "b@example.test"),
										"student", "Test Student", "MODULE", "PAYTEST", new Date()));
					}
					throw new UnsupportedOperationException(method.getName());
				});
		ReflectionTestUtils.setField(controller, "postponementService", notificationService);
		return controller;
	}

	@Test
	public void checkoutReturnAndRefreshPersistOnePaymentWithoutWebhooks() throws Exception {
		Payment payment = payment();
		AtomicInteger sends = new AtomicInteger();
		PaymentController controller = notificationController(new Mail() {
			@Override public void sendLecturerNotificationMail(LecturerNotification notification) { sends.incrementAndGet(); }
		});
		MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).build();
		PaymentServiceImpl target = AopTestUtils.getTargetObject(service);
		ReflectionTestUtils.setField(target, "stripeGateway", new SessionGateway(null));
		try {
			String applicationId = Long.toString(payment.getApplicationId());
			mvc.perform(post("/student/payments/pay/MODULE/{id}", applicationId).principal(() -> "student"))
					.andExpect(status().is3xxRedirection())
					.andExpect(header().string("Location", "https://checkout.stripe.test/new"));
			String id = "cs_new_" + payment.getPaymentId();
			assertNotNull(payments.findAttemptBySessionId(id));

			mvc.perform(get("/student/payments/cancel").param("applicationType", "MODULE")
					.param("applicationId", applicationId).principal(() -> "student"))
					.andExpect(status().is3xxRedirection());
			assertFalse(payments.findById(payment.getPaymentId()).isSucceeded());
			assertEquals(0, sends.get());
			assertTrue(postponements.applicationBelongsToStudent("MODULE", payment.getApplicationId(), "student"));

			SessionGateway stripe = new SessionGateway(stripeSession(payment, id, "paid", 5000));
			ReflectionTestUtils.setField(target, "stripeGateway", stripe);
			for (int i = 0; i < 2; i++) {
				mvc.perform(get("/student/payments/success").param("applicationType", "MODULE")
						.param("applicationId", applicationId).param("session_id", id).principal(() -> "student"))
						.andExpect(status().isOk())
						.andExpect(view().name("paymentConfirmation"))
						.andExpect(model().attribute("verified", true));
			}
			assertEquals(2, stripe.retrieved);
			assertEquals(1, payments.listAttempts(payment.getPaymentId()).size());
			assertEquals(PaymentAttempt.PAID, payments.findAttemptBySessionId(id).getAttemptStatus());
			assertEquals("pi_" + id, payments.findById(payment.getPaymentId()).getStripePaymentIntentId());
			assertTrue(payments.findById(payment.getPaymentId()).isSucceeded());
			assertEquals(2, sends.get());
			assertEquals(Payment.NOTIFICATION_SENT, payments.findById(payment.getPaymentId()).getLecturerNotificationStatus());
		} finally {
			ReflectionTestUtils.setField(target, "stripeGateway", gateway);
		}
	}

	@Test
	public void failedNotificationDoesNotUndoPaymentOrRetryOnRefresh() {
		Payment payment = payment();
		PaymentAttempt attempt = attempt(payment);
		AtomicInteger sends = new AtomicInteger();
		PaymentController controller = notificationController(new Mail() {
			@Override public void sendLecturerNotificationMail(LecturerNotification notification) {
				if (sends.incrementAndGet() == 1) throw new org.springframework.mail.MailSendException("SMTP unavailable");
			}
		});
		withGateway(new SessionGateway(stripeSession(payment, attempt.getStripeSessionId(), "paid", 5000)), () -> {
			for (int i = 0; i < 2; i++) {
				org.springframework.ui.ModelMap model = new org.springframework.ui.ModelMap();
				controller.success("MODULE", payment.getApplicationId(), attempt.getStripeSessionId(), () -> "student", model);
				assertEquals(Boolean.TRUE, model.get("verified"));
			}
		});
		assertEquals("Both lecturers are attempted only once", 2, sends.get());
		Payment saved = payments.findById(payment.getPaymentId());
		assertTrue(saved.isSucceeded());
		assertEquals(Payment.NOTIFICATION_FAILED, saved.getLecturerNotificationStatus());
	}

	@Test
	public void notificationClaimIsAtomicAndRequiresSuccessfulPayment() throws Exception {
		Payment payment = payment();
		assertFalse(payments.claimLecturerNotification(payment.getPaymentId()));
		payments.markPaymentSucceeded(payment, "pi_claim_" + payment.getPaymentId());
		ExecutorService pool = Executors.newFixedThreadPool(2);
		CountDownLatch start = new CountDownLatch(1);
		try {
			Future<Boolean> first = pool.submit(() -> { start.await(); return payments.claimLecturerNotification(payment.getPaymentId()); });
			Future<Boolean> second = pool.submit(() -> { start.await(); return payments.claimLecturerNotification(payment.getPaymentId()); });
			start.countDown();
			assertNotEquals(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
			assertEquals(Payment.NOTIFICATION_CLAIMED,
					payments.findById(payment.getPaymentId()).getLecturerNotificationStatus());
		} finally {
			pool.shutdownNow();
		}
	}

	@Test
	public void programmePaymentNotifiesUsingTheSavedGroup() {
		Payment payment = programmePayment();
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		if (jdbc.queryForObject("select count(*) from lecturer where Lect_ID = 'L999'", Integer.class) == 0) {
			jdbc.update("insert into lecturer (Lect_ID, Firstname, Surname, Lecturer_Email) values ('L999', 'Test', 'Lecturer', 'lecturer@example.test')");
		}
		int child = postponements.createPostponementGetId("student", "L999", "PAYTEST", "TEST");
		jdbc.update("update postponements set Group_ID = ?, Application_Type = 'PROGRAMME' where Pos_ID = ?",
				payment.getApplicationId(), child);
		assertTrue(postponements.listPendingPostponementDetailsByLecturer("L999").isEmpty());
		PaymentAttempt attempt = attempt(payment);
		AtomicInteger sends = new AtomicInteger();
		PaymentController controller = notificationController(new Mail() {
			@Override public void sendLecturerNotificationMail(LecturerNotification notification) {
				assertEquals("L999", notification.getLecturer().getLectId());
				assertEquals("PROGRAMME", notification.getApplicationType());
				sends.incrementAndGet();
			}
		});
		ReflectionTestUtils.setField(controller, "postponementService", postponementService);
		withGateway(new SessionGateway(stripeSession(payment, attempt.getStripeSessionId(), "paid", 10000)), () -> {
			org.springframework.ui.ModelMap model = new org.springframework.ui.ModelMap();
			controller.success("PROGRAMME", payment.getApplicationId(), attempt.getStripeSessionId(), () -> "student", model);
			assertEquals(Boolean.TRUE, model.get("verified"));
		});
		assertEquals(1, sends.get());
		assertEquals(child, postponements.listPendingPostponementDetailsByLecturer("L999").get(0).getPosId());
		assertEquals(Payment.NOTIFICATION_SENT, payments.findById(payment.getPaymentId()).getLecturerNotificationStatus());
	}

	@Test
	public void legacyNotificationsAreNeverAutomaticallyClaimed() {
		Payment payment = payment();
		payments.markPaymentSucceeded(payment, "pi_legacy_" + payment.getPaymentId());
		new JdbcTemplate(dataSource).update("update payments set Lecturer_Notification_Status = 'LEGACY' where Payment_ID = ?",
				payment.getPaymentId());
		assertFalse(payments.claimLecturerNotification(payment.getPaymentId()));
	}

	@Test
	public void browserReturnConfirmsBothFeesAndSharesWebhookIdempotency() {
		for (Payment payment : new Payment[] { payment(), programmePayment() }) {
			PaymentAttempt attempt = attempt(payment);
			String id = attempt.getStripeSessionId();
			Session stripe = stripeSession(payment, id, "paid", payment.getAmountMinor());
			withGateway(new SessionGateway(stripe), () -> {
				assertTrue(service.confirmCheckoutReturn(payment.getApplicationType(), payment.getApplicationId(), "student", id));
				Date paidAt = payments.findById(payment.getPaymentId()).getPaidAt();
				assertTrue(service.confirmCheckoutReturn(payment.getApplicationType(), payment.getApplicationId(), "student", id));
				service.processVerifiedWebhook(event("evt_browser_" + attempt.getAttemptId(), "checkout.session.completed",
						session(payment, id, "paid", payment.getAmountMinor())));
				assertEquals(paidAt, payments.findById(payment.getPaymentId()).getPaidAt());
				assertEquals(PaymentAttempt.PAID, payments.findAttemptBySessionId(id).getAttemptStatus());
				assertTrue(service.hasSucceeded(payment.getApplicationType(), payment.getApplicationId()));
			});
		}
	}

	@Test
	public void browserReturnAfterWebhookRemainsIdempotent() {
		Payment payment = payment();
		PaymentAttempt attempt = attempt(payment);
		String id = attempt.getStripeSessionId();
		service.processVerifiedWebhook(event("evt_before_browser_" + attempt.getAttemptId(), "checkout.session.completed",
				session(payment, id, "paid", 5000)));
		Date paidAt = payments.findById(payment.getPaymentId()).getPaidAt();
		withGateway(new SessionGateway(stripeSession(payment, id, "paid", 5000)), () -> {
			assertTrue(service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", id));
			assertEquals(paidAt, payments.findById(payment.getPaymentId()).getPaidAt());
		});
	}

	@Test
	public void browserReturnRejectsMismatchesAndUnpaidSessions() {
		Payment payment = payment();
		PaymentAttempt attempt = attempt(payment);
		String id = attempt.getStripeSessionId();
		Session stripe = stripeSession(payment, id, "paid", 5000);
		SessionGateway stub = new SessionGateway(stripe);
		withGateway(stub, () -> {
			assertThrows(AccessDeniedException.class,
					() -> service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "other", id));
			assertThrows(IllegalArgumentException.class,
					() -> service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", null));
			assertThrows(IllegalArgumentException.class,
					() -> service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", " "));
			assertThrows(IllegalArgumentException.class,
					() -> service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", "cs_unknown"));
			Payment otherPayment = payment();
			PaymentAttempt otherAttempt = attempt(otherPayment);
			assertThrows(IllegalArgumentException.class, () -> service.confirmCheckoutReturn(
					"MODULE", payment.getApplicationId(), "student", otherAttempt.getStripeSessionId()));
			assertEquals(0, stub.retrieved);
			stripe.setId("cs_wrong");
			assertThrows(IllegalArgumentException.class,
					() -> service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", id));
			stripe.setId(id);
			stripe.setAmountTotal(100L);
			assertThrows(IllegalArgumentException.class,
					() -> service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", id));
			stripe.setAmountTotal(5000L);
			stripe.setCurrency("usd");
			assertThrows(IllegalArgumentException.class,
					() -> service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", id));
			stripe.setCurrency("eur");
			for (String key : new String[] { "payment_id", "application_id", "application_type", "student_id" }) {
				String original = stripe.getMetadata().put(key, "wrong");
				assertThrows(IllegalArgumentException.class,
						() -> service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", id));
				stripe.getMetadata().put(key, original);
			}
			stripe.setPaymentIntent(null);
			assertThrows(IllegalArgumentException.class,
					() -> service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", id));
			stripe.setPaymentIntent("pi_" + id);
			stripe.setStatus("open");
			assertFalse(service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", id));
			assertThrows(IllegalStateException.class, () -> service.createCheckoutSession(
					"MODULE", payment.getApplicationId(), "student",
					"https://example.test/success?session_id={CHECKOUT_SESSION_ID}", "https://example.test/cancel"));
			stripe.setStatus("complete");
			stripe.setPaymentStatus("unpaid");
			assertFalse(service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", id));
			assertFalse(service.hasSucceeded("MODULE", payment.getApplicationId()));
			assertEquals(PaymentAttempt.PENDING, payments.findAttemptBySessionId(id).getAttemptStatus());
		});
	}

	@Test
	public void browserReturnRejectsPaymentWithoutTheStudentsApplication() {
		Payment payment = payments.createObligation("MODULE", Integer.MAX_VALUE, "student", 5000);
		PaymentAttempt attempt = attempt(payment);
		String id = attempt.getStripeSessionId();
		withGateway(new SessionGateway(stripeSession(payment, id, "paid", 5000)), () -> {
			assertThrows(IllegalArgumentException.class,
					() -> service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", id));
			assertFalse(service.hasSucceeded("MODULE", payment.getApplicationId()));
		});
	}

	@Test
	public void resumingCompletedCheckoutVerifiesInsteadOfCreatingAnotherSession() {
		Payment payment = payment();
		PaymentAttempt attempt = attempt(payment);
		String id = attempt.getStripeSessionId();
		Session stripe = stripeSession(payment, id, "paid", 5000);
		stripe.setStatus("complete");
		withGateway(new SessionGateway(stripe), () -> {
			assertEquals("https://example.test/success?session_id=" + id, service.createCheckoutSession(
					"MODULE", payment.getApplicationId(), "student",
					"https://example.test/success?session_id={CHECKOUT_SESSION_ID}", "https://example.test/cancel"));
			assertTrue(service.hasSucceeded("MODULE", payment.getApplicationId()));
			assertEquals(1, payments.listAttempts(payment.getPaymentId()).size());
		});
	}

	@Test
	public void missingObligationIsRecreatedForAValidLegacyApplication() {
		int applicationId = postponements.createPostponementGetId(
				"student", "lecturer", "LEGACY", "TEST");
		assertNull(payments.findByApplication("MODULE", applicationId));

		withGateway(new SessionGateway(null), () -> assertEquals(
				"https://checkout.stripe.test/new",
				service.createCheckoutSession("MODULE", applicationId, "student",
						"https://example.test/success?session_id={CHECKOUT_SESSION_ID}",
						"https://example.test/cancel")));

		Payment payment = payments.findByApplication("MODULE", applicationId);
		assertNotNull(payment);
		assertEquals("student", payment.getStudentId());
		assertEquals(5000, payment.getAmountMinor());
		assertEquals(Payment.PROCESSING, payment.getPaymentStatus());
	}

	@Test
	public void browserConfirmationMakesApplicationEligibleForLecturerReview() {
		Payment payment = payment();
		PaymentAttempt attempt = attempt(payment);
		String id = attempt.getStripeSessionId();
		long before = postponements.countPendingPostponementDetailsByLecturer("lecturer");
		withGateway(new SessionGateway(stripeSession(payment, id, "paid", 5000)), () -> {
			assertTrue(service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", id));
			assertEquals(before + 1, postponements.countPendingPostponementDetailsByLecturer("lecturer"));
		});
	}

	@Test
	public void simultaneousBrowserAndWebhookConfirmOnlyOnce() throws Exception {
		Payment payment = payment();
		PaymentAttempt attempt = attempt(payment);
		String id = attempt.getStripeSessionId();
		PaymentServiceImpl target = AopTestUtils.getTargetObject(service);
		ReflectionTestUtils.setField(target, "stripeGateway", new SessionGateway(stripeSession(payment, id, "paid", 5000)));
		ExecutorService executor = Executors.newFixedThreadPool(3);
		CountDownLatch start = new CountDownLatch(1);
		try {
			java.util.concurrent.Callable<Boolean> browser = () -> {
				start.await();
				return service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", id);
			};
			Future<Boolean> first = executor.submit(browser);
			Future<Boolean> second = executor.submit(browser);
			Future<?> webhook = executor.submit(() -> {
				start.await();
				service.processVerifiedWebhook(event("evt_concurrent_" + attempt.getAttemptId(),
						"checkout.session.completed", session(payment, id, "paid", 5000)));
				return null;
			});
			start.countDown();
			assertTrue(first.get(20, TimeUnit.SECONDS));
			assertTrue(second.get(20, TimeUnit.SECONDS));
			webhook.get(20, TimeUnit.SECONDS);
			assertTrue(service.hasSucceeded("MODULE", payment.getApplicationId()));
			assertEquals(1, payments.listAttempts(payment.getPaymentId()).size());
			assertEquals("pi_" + id, payments.findById(payment.getPaymentId()).getStripePaymentIntentId());
		} finally {
			executor.shutdownNow();
			ReflectionTestUtils.setField(target, "stripeGateway", gateway);
		}
	}

	@Test
	public void expiredSessionCanBeReplacedAndOldPaidSessionCannotOverwriteNewPayment() {
		Payment payment = payment();
		PaymentAttempt first = attempt(payment);
		String oldId = first.getStripeSessionId();
		Session expired = stripeSession(payment, oldId, "unpaid", 5000);
		expired.setStatus("expired");
		withGateway(new SessionGateway(expired), () -> {
			assertEquals("https://checkout.stripe.test/new", service.createCheckoutSession(
					"MODULE", payment.getApplicationId(), "student", "https://example.test/success",
					"https://example.test/cancel"));
			assertEquals(PaymentAttempt.EXPIRED, payments.findAttemptBySessionId(oldId).getAttemptStatus());
			String newId = "cs_new_" + payment.getPaymentId();
			service.processVerifiedWebhook(event("evt_new_" + first.getAttemptId(), "checkout.session.completed",
					session(payment, newId, "paid", 5000)));
			expired.setPaymentStatus("paid");
			expired.setStatus("complete");
			assertThrows(IllegalStateException.class,
					() -> service.confirmCheckoutReturn("MODULE", payment.getApplicationId(), "student", oldId));
			assertEquals("pi_" + newId, payments.findById(payment.getPaymentId()).getStripePaymentIntentId());
		});
	}

	@Test
	public void obligationsUseTheCorrectFees() {
		assertEquals(5000, service.createObligation("MODULE", System.nanoTime(), "student").getAmountMinor());
		assertEquals(10000, service.createObligation("PROGRAMME", System.nanoTime(), "student").getAmountMinor());
	}

	@Test
	public void checkoutReservationIsReusedAndOnlyPaidEventConfirmsPayment() {
		Payment payment = payment();
		PaymentAttempt attempt = payments.reserveAttempt(payment.getPaymentId());
		assertEquals(attempt.getAttemptId(), payments.reserveAttempt(payment.getPaymentId()).getAttemptId());
		String sessionId = "cs_" + attempt.getAttemptId();
		payments.attachSession(attempt.getAttemptId(), sessionId);
		assertFalse(payments.findById(payment.getPaymentId()).isSucceeded());
		Event paid = event("evt_paid_" + attempt.getAttemptId(), "checkout.session.completed",
				session(payment, sessionId, "paid", 5000));
		service.processVerifiedWebhook(paid);
		service.processVerifiedWebhook(paid);
		service.processVerifiedWebhook(event("evt_late_" + attempt.getAttemptId(), "checkout.session.expired",
				session(payment, sessionId, "unpaid", 5000)));
		assertTrue(payments.findById(payment.getPaymentId()).isSucceeded());
		assertEquals(PaymentAttempt.PAID, payments.findAttemptBySessionId(sessionId).getAttemptStatus());
	}

	@Test
	public void invalidAmountRollsBackAndEventCanBeRetried() {
		Payment payment = payment();
		PaymentAttempt attempt = payments.reserveAttempt(payment.getPaymentId());
		String sessionId = "cs_" + attempt.getAttemptId();
		payments.attachSession(attempt.getAttemptId(), sessionId);
		String eventId = "evt_retry_" + attempt.getAttemptId();
		assertThrows(IllegalArgumentException.class, () -> service.processVerifiedWebhook(
				event(eventId, "checkout.session.completed", session(payment, sessionId, "paid", 100))));
		assertFalse(payments.findById(payment.getPaymentId()).isSucceeded());
		service.processVerifiedWebhook(event(eventId, "checkout.session.completed", session(payment, sessionId, "paid", 5000)));
		assertTrue(payments.findById(payment.getPaymentId()).isSucceeded());
	}

	@Test
	public void refundWebhookCorrelatesReservationAndDoesNotRegressSuccess() {
		Payment payment = payment();
		payments.markPaymentSucceeded(payment, "pi_refund_" + payment.getPaymentId());
		payment = payments.findById(payment.getPaymentId());
		Refund refund = payments.createRefund(payment, 2500, "test", 0);
		String data = "{\"id\":\"re_" + refund.getRefundId() + "\",\"object\":\"refund\","
				+ "\"payment_intent\":\"" + payment.getStripePaymentIntentId() + "\",\"amount\":2500,"
				+ "\"currency\":\"eur\",\"status\":\"succeeded\",\"metadata\":{\"local_refund_id\":\""
				+ refund.getRefundId() + "\"}}";
		service.processVerifiedWebhook(event("evt_refund_" + refund.getRefundId(), "refund.updated", data));
		assertEquals(Refund.SUCCEEDED, payments.findRefundById(refund.getRefundId()).getRefundStatus());
		payments.markRefundSubmitted(refund, "re_" + refund.getRefundId());
		assertEquals(Refund.SUCCEEDED, payments.findRefundById(refund.getRefundId()).getRefundStatus());
		assertThrows(IllegalStateException.class, () -> payments.markRefundStatus(refund, Refund.FAILED));
	}

	@Test
	public void uncertainRefundKeepsReservationForReconciliation() throws Exception {
		authenticateRefundAdministrator();
		Payment payment = payment();
		payments.markPaymentSucceeded(payment, "pi_timeout_" + payment.getPaymentId());
		PaymentServiceImpl target = AopTestUtils.getTargetObject(service);
		StripeGateway failing = new StripeGateway() {
			@Override public CheckoutSessionResult createCheckoutSession(Payment p, String s, String c, String key) {
				throw new UnsupportedOperationException();
			}
			@Override public CheckoutSessionResult retrieveCheckoutSession(String id) { throw new UnsupportedOperationException(); }
			@Override public Session retrieveSession(String id) { throw new UnsupportedOperationException(); }
			@Override public com.stripe.model.Refund retrieveRefund(String id) { throw new UnsupportedOperationException(); }
			@Override public Event constructWebhookEvent(String payload, String signature) { throw new UnsupportedOperationException(); }
			@Override public String createRefund(Payment p, long amount, String reason, long id) {
				throw new IllegalStateException("simulated timeout");
			}
		};
		ReflectionTestUtils.setField(target, "stripeGateway", failing);
		try {
			assertThrows(IllegalStateException.class, () -> service.initiateRefund(payment.getPaymentId(), 2500, "test"));
			assertEquals(Refund.PENDING, payments.listRefunds(payment.getPaymentId()).get(0).getRefundStatus());
			assertEquals(987654, payments.listRefunds(payment.getPaymentId()).get(0).getInitiatedBy());
			assertThrows(IllegalStateException.class,
					() -> service.initiateRefund(payment.getPaymentId(), 2500, "test"));
		} finally {
			ReflectionTestUtils.setField(target, "stripeGateway", gateway);
		}
	}

	@Test
	public void refundRequiresAnEnabledAdministrator() {
		assertThrows(AccessDeniedException.class, () -> service.initiateRefund(1, 100, "test"));
		assertThrows(AccessDeniedException.class, () -> service.reconcileRefund(1, 1, "re_test"));
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
				"student", "test", AuthorityUtils.createAuthorityList("ROLE_USER")));
		assertThrows(AccessDeniedException.class, () -> service.initiateRefund(1, 100, "test"));
		assertThrows(AccessDeniedException.class, () -> service.reconcileRefund(1, 1, "re_test"));
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
				"missing-admin", "test", AuthorityUtils.createAuthorityList("ROLE_ADMIN")));
		assertThrows(AccessDeniedException.class, () -> service.initiateRefund(1, 100, "test"));
		assertThrows(AccessDeniedException.class, () -> service.reconcileRefund(1, 1, "re_test"));
		authenticateRefundAdministrator();
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		jdbc.update("update users set ENABLED = false where USERNAME = 'refund-admin'");
		try {
			assertThrows(AccessDeniedException.class, () -> service.reconcileRefund(1, 1, "re_test"));
		} finally {
			jdbc.update("update users set ENABLED = true where USERNAME = 'refund-admin'");
		}
	}

	@Test
	public void refundReconciliationRecoversAnUncertainReservationAndIsIdempotent() {
		authenticateRefundAdministrator();
		Payment payment = payment();
		payments.markPaymentSucceeded(payment, "pi_reconcile_" + payment.getPaymentId());
		Payment paid = payments.findById(payment.getPaymentId());
		Refund refund = payments.createRefund(paid, 2500, "test", 987654);
		String reference = "re_test_" + refund.getRefundId();
		com.stripe.model.Refund remote = stripeRefund(paid, refund, "succeeded", 2500,
				Long.toString(refund.getRefundId()));
		withGateway(new SessionGateway(null) {
			@Override public com.stripe.model.Refund retrieveRefund(String id) { return remote; }
		}, () -> {
			PaymentController mvc = notificationController(new Mail());
			var flash = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
			assertEquals("redirect:/admin/payments/" + paid.getPaymentId(),
					mvc.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), reference, flash));
			assertEquals("Verified refund status: SUCCEEDED", flash.getFlashAttributes().get("message"));
			Refund verified = payments.findRefundById(refund.getRefundId());
			assertEquals(reference, verified.getStripeRefundId());
			assertEquals(Refund.SUCCEEDED, verified.getRefundStatus());
			assertNotNull(verified.getCompletedAt());
			PaymentRestController rest = new PaymentRestController();
			ReflectionTestUtils.setField(rest, "paymentService", service);
			rest.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), null);
			assertEquals(verified.getCompletedAt(), payments.findRefundById(refund.getRefundId()).getCompletedAt());
		});
	}

	@Test
	public void refundReconciliationRejectsMismatchesAndTerminalRegression() {
		authenticateRefundAdministrator();
		Payment payment = payment();
		payments.markPaymentSucceeded(payment, "pi_verify_" + payment.getPaymentId());
		Payment paid = payments.findById(payment.getPaymentId());
		Payment otherPayment = payment();
		payments.markPaymentSucceeded(otherPayment, "pi_other_" + otherPayment.getPaymentId());
		Payment otherPaid = payments.findById(otherPayment.getPaymentId());
		Refund refund = payments.createRefund(paid, 2500, "test", 987654);
		String reference = "re_test_" + refund.getRefundId();
		com.stripe.model.Refund[] remote = { stripeRefund(paid, refund, "succeeded", 1,
				Long.toString(refund.getRefundId())) };
		withGateway(new SessionGateway(null) {
			@Override public com.stripe.model.Refund retrieveRefund(String id) { return remote[0]; }
		}, () -> {
			assertThrows(IllegalArgumentException.class,
					() -> service.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), null));
			assertThrows(IllegalArgumentException.class,
					() -> service.reconcileRefund(paid.getPaymentId() + 1, refund.getRefundId(), reference));
			assertThrows(IllegalStateException.class,
					() -> service.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), reference));
			remote[0] = stripeRefund(paid, refund, "succeeded", 2500, "other");
			assertThrows(IllegalStateException.class,
					() -> service.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), reference));
			remote[0] = stripeRefund(paid, refund, "succeeded", 2500, Long.toString(refund.getRefundId()));
			remote[0].setCurrency("usd");
			assertThrows(IllegalStateException.class,
					() -> service.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), reference));
			remote[0] = stripeRefund(paid, refund, "succeeded", 2500, Long.toString(refund.getRefundId()));
			remote[0].setId("re_other");
			assertThrows(IllegalStateException.class,
					() -> service.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), reference));
			remote[0] = stripeRefund(otherPaid, refund, "succeeded", 2500, Long.toString(refund.getRefundId()));
			assertThrows(IllegalStateException.class,
					() -> service.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), reference));
			remote[0] = stripeRefund(paid, refund, "unknown", 2500, Long.toString(refund.getRefundId()));
			assertThrows(IllegalStateException.class,
					() -> service.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), reference));
			assertEquals(Refund.PENDING, payments.findRefundById(refund.getRefundId()).getRefundStatus());
			assertNull(payments.findRefundById(refund.getRefundId()).getStripeRefundId());
			remote[0] = stripeRefund(paid, refund, "pending", 2500, Long.toString(refund.getRefundId()));
			assertEquals(Refund.PROCESSING, service.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), reference)
					.getRefundStatus());
			remote[0] = stripeRefund(paid, refund, "failed", 2500, Long.toString(refund.getRefundId()));
			assertEquals(Refund.FAILED, service.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), null)
					.getRefundStatus());
			remote[0] = stripeRefund(paid, refund, "pending", 2500, Long.toString(refund.getRefundId()));
			assertThrows(IllegalStateException.class,
					() -> service.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), null));
			assertThrows(IllegalArgumentException.class,
					() -> service.reconcileRefund(paid.getPaymentId(), refund.getRefundId(), "re_different"));
			assertEquals(Refund.FAILED, payments.findRefundById(refund.getRefundId()).getRefundStatus());
		});
	}

	@Test
	public void mvcAndRestRefundsRecordTheAuthenticatedAdministrator() {
		authenticateRefundAdministrator();
		Payment mvcPayment = payment();
		Payment restPayment = payment();
		payments.markPaymentSucceeded(mvcPayment, "pi_mvc_" + mvcPayment.getPaymentId());
		payments.markPaymentSucceeded(restPayment, "pi_rest_" + restPayment.getPaymentId());
		StripeGateway stub = new SessionGateway(null) {
			@Override public String createRefund(Payment p, long amount, String reason, long id) {
				return "re_test_" + id;
			}
		};
		withGateway(stub, () -> {
			PaymentController mvc = notificationController(new Mail());
			var flash = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
			assertEquals("redirect:/admin/payments/" + mvcPayment.getPaymentId(),
					mvc.refund(mvcPayment.getPaymentId(), "PARTIAL", 1000L, "test",
							() -> "refund-admin", flash));
			assertEquals("Refund submitted to Stripe.", flash.getFlashAttributes().get("message"));
			PaymentRestController rest = new PaymentRestController();
			ReflectionTestUtils.setField(rest, "paymentService", service);
			rest.refund(restPayment.getPaymentId(), 1000, "test");
			assertEquals(987654, payments.listRefunds(mvcPayment.getPaymentId()).get(0).getInitiatedBy());
			assertEquals(987654, payments.listRefunds(restPayment.getPaymentId()).get(0).getInitiatedBy());
		});
	}

	@Test
	public void refundAmountsCannotOverflowTheRemainingBalance() {
		Payment payment = payment();
		payments.markPaymentSucceeded(payment, "pi_overflow_" + payment.getPaymentId());
		Payment paid = payments.findById(payment.getPaymentId());
		assertThrows(IllegalArgumentException.class, () -> payments.createRefund(paid, Long.MAX_VALUE, "test", 0));
	}

	@Test
	public void simultaneousReservationsUseOneAttempt() throws Exception {
		Payment payment = payment();
		ExecutorService executor = Executors.newFixedThreadPool(2);
		CountDownLatch start = new CountDownLatch(1);
		try {
			java.util.concurrent.Callable<Long> reserve = () -> {
				start.await();
				return payments.reserveAttempt(payment.getPaymentId()).getAttemptId();
			};
			Future<Long> first = executor.submit(reserve);
			Future<Long> second = executor.submit(reserve);
			start.countDown();
			assertEquals(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
			assertEquals(1, payments.listAttempts(payment.getPaymentId()).size());
		} finally {
			executor.shutdownNow();
		}
	}

	@Test
	public void acceptsValidSignatureAndRejectsInvalidSignature() throws Exception {
		String secret = "whsec_local_test";
		String payload = "{\"id\":\"evt_signature\",\"object\":\"event\",\"type\":\"example\"}";
		long timestamp = System.currentTimeMillis() / 1000;
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
		String signature = HexFormat.of().formatHex(mac.doFinal((timestamp + "." + payload).getBytes(StandardCharsets.UTF_8)));
		StripeGateway gateway = new StripeGatewayImpl(new MockEnvironment().withProperty("STRIPE_WEBHOOK_SECRET", secret));
		assertEquals("evt_signature", gateway.constructWebhookEvent(payload, "t=" + timestamp + ",v1=" + signature).getId());
		assertThrows(IllegalArgumentException.class,
				() -> gateway.constructWebhookEvent(payload, "t=" + timestamp + ",v1=invalid"));
	}
}
