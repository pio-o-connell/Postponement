package com.postponementsystem.service;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

import com.postponementsystem.domain.Payment;
import com.postponementsystem.domain.PaymentAttempt;
import com.postponementsystem.domain.Refund;
import com.postponementsystem.repository.PaymentDAO;
import com.stripe.Stripe;
import com.stripe.model.Event;
import com.stripe.net.ApiResource;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration("classpath:test-repository-context.xml")
public class PaymentProcessingTest {
	@Autowired private PaymentDAO payments;
	@Autowired private PaymentService service;
	@Autowired private StripeGateway gateway;

	private Payment payment() {
		return payments.createObligation("MODULE", System.nanoTime(), "student", 5000);
	}

	private Event event(String id, String type, String object) {
		String json = "{\"id\":\"" + id + "\",\"object\":\"event\",\"api_version\":\""
				+ Stripe.API_VERSION + "\",\"type\":\"" + type + "\",\"data\":{\"object\":" + object + "}}";
		return ApiResource.GSON.fromJson(json, Event.class);
	}

	private String session(Payment payment, String id, String status, long amount) {
		return "{\"id\":\"" + id + "\",\"object\":\"checkout.session\",\"payment_status\":\"" + status
				+ "\",\"currency\":\"eur\",\"amount_total\":" + amount + ",\"payment_intent\":\"pi_" + id
				+ "\",\"metadata\":{\"payment_id\":\"" + payment.getPaymentId()
				+ "\",\"application_id\":\"" + payment.getApplicationId()
				+ "\",\"application_type\":\"MODULE\",\"student_id\":\"student\"}}";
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
		Payment payment = payment();
		payments.markPaymentSucceeded(payment, "pi_timeout_" + payment.getPaymentId());
		PaymentServiceImpl target = AopTestUtils.getTargetObject(service);
		StripeGateway failing = new StripeGateway() {
			@Override public CheckoutSessionResult createCheckoutSession(Payment p, String s, String c, String key) {
				throw new UnsupportedOperationException();
			}
			@Override public CheckoutSessionResult retrieveCheckoutSession(String id) { throw new UnsupportedOperationException(); }
			@Override public Event constructWebhookEvent(String payload, String signature) { throw new UnsupportedOperationException(); }
			@Override public String createRefund(Payment p, long amount, String reason, long id) {
				throw new IllegalStateException("simulated timeout");
			}
		};
		ReflectionTestUtils.setField(target, "stripeGateway", failing);
		try {
			assertThrows(IllegalStateException.class, () -> service.initiateRefund(payment.getPaymentId(), 2500, "test", 0));
			assertEquals(Refund.PENDING, payments.listRefunds(payment.getPaymentId()).get(0).getRefundStatus());
			assertThrows(IllegalStateException.class,
					() -> service.initiateRefund(payment.getPaymentId(), 2500, "test", 0));
		} finally {
			ReflectionTestUtils.setField(target, "stripeGateway", gateway);
		}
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
