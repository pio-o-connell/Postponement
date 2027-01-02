package com.postponementsystem.service;

import com.postponementsystem.domain.Payment;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;

public interface StripeGateway {
	CheckoutSessionResult createCheckoutSession(Payment payment, String successUrl, String cancellationUrl,
			String idempotencyKey);
	CheckoutSessionResult retrieveCheckoutSession(String sessionId);
	Session retrieveSession(String sessionId);
	Event constructWebhookEvent(String payload, String signatureHeader);
	String createRefund(Payment payment, long amountMinor, String reason, long refundId);
	com.stripe.model.Refund retrieveRefund(String stripeRefundId);

	record CheckoutSessionResult(String sessionId, String paymentIntentId, String checkoutUrl) {}
}
