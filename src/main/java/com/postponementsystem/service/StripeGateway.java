package com.postponementsystem.service;

import com.postponementsystem.domain.Payment;
import com.stripe.model.Event;

public interface StripeGateway {
	CheckoutSessionResult createCheckoutSession(Payment payment, String successUrl, String cancellationUrl,
			String idempotencyKey);
	CheckoutSessionResult retrieveCheckoutSession(String sessionId);
	Event constructWebhookEvent(String payload, String signatureHeader);
	String createRefund(Payment payment, long amountMinor, String reason, long refundId);

	record CheckoutSessionResult(String sessionId, String paymentIntentId, String checkoutUrl) {}
}
