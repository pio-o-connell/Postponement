package com.postponementsystem.service;

import com.postponementsystem.domain.Payment;
import com.stripe.model.Event;

public interface StripeGateway {
	CheckoutSessionResult createCheckoutSession(Payment payment, String successUrl, String cancellationUrl);
	Event constructWebhookEvent(String payload, String signatureHeader);
	String createRefund(Payment payment, long amountMinor, String reason);

	record CheckoutSessionResult(String sessionId, String paymentIntentId, String checkoutUrl) {}
}
