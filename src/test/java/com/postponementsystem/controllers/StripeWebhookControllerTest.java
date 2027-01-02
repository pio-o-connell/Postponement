package com.postponementsystem.controllers;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.Proxy;

import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.postponementsystem.domain.Payment;
import com.postponementsystem.service.PaymentService;
import com.postponementsystem.service.StripeGateway;
import com.stripe.model.Event;

public class StripeWebhookControllerTest {
	private StripeWebhookController controller(boolean validSignature) {
		Event event = new Event();
		event.setId("evt_test");
		StripeGateway gateway = new StripeGateway() {
			@Override public Event constructWebhookEvent(String payload, String signature) {
				if (!validSignature) throw new IllegalArgumentException("Invalid signature");
				return event;
			}
			@Override public CheckoutSessionResult createCheckoutSession(Payment p, String s, String c, String key) {
				throw new UnsupportedOperationException();
			}
			@Override public CheckoutSessionResult retrieveCheckoutSession(String id) { throw new UnsupportedOperationException(); }
			@Override public com.stripe.model.checkout.Session retrieveSession(String id) { throw new UnsupportedOperationException(); }
			@Override public com.stripe.model.Refund retrieveRefund(String id) { throw new UnsupportedOperationException(); }
			@Override public String createRefund(Payment p, long amount, String reason, long id) {
				throw new UnsupportedOperationException();
			}
		};
		PaymentService payments = (PaymentService) Proxy.newProxyInstance(PaymentService.class.getClassLoader(),
				new Class<?>[] { PaymentService.class }, (proxy, method, args) -> {
					throw new IllegalArgumentException("Processing failure");
				});
		StripeWebhookController controller = new StripeWebhookController();
		ReflectionTestUtils.setField(controller, "stripeGateway", gateway);
		ReflectionTestUtils.setField(controller, "paymentService", payments);
		return controller;
	}

	@Test
	public void invalidSignaturesAreRejectedWithoutRetry() {
		assertEquals(400, controller(false).receive("{}", "invalid").getStatusCode().value());
	}

	@Test
	public void verifiedEventProcessingFailuresRequestRetry() {
		assertEquals(500, controller(true).receive("{}", "valid").getStatusCode().value());
	}
}
