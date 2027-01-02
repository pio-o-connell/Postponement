package com.postponementsystem.service;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import com.postponementsystem.domain.Payment;
import com.stripe.exception.StripeException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.net.RequestOptions;
import com.stripe.param.checkout.SessionCreateParams;
import com.stripe.param.RefundCreateParams;

@Service
public class StripeGatewayImpl implements StripeGateway {
	private final Environment environment;

	public StripeGatewayImpl(Environment environment) {
		this.environment = environment;
	}

	@Override
	public CheckoutSessionResult createCheckoutSession(Payment payment, String successUrl, String cancellationUrl,
			String idempotencyKey) {
		String description = "MODULE".equals(payment.getApplicationType())
				? "Postponement application " + payment.getApplicationId()
				: "Programme postponement application " + payment.getApplicationId();
		SessionCreateParams params = SessionCreateParams.builder()
				.setMode(SessionCreateParams.Mode.PAYMENT)
				.setSuccessUrl(successUrl)
				.setCancelUrl(cancellationUrl)
				.putMetadata("payment_id", Long.toString(payment.getPaymentId()))
				.putMetadata("application_id", Long.toString(payment.getApplicationId()))
				.putMetadata("application_type", payment.getApplicationType())
				.putMetadata("student_id", payment.getStudentId())
				.setCustomerEmail(null)
				.setSubmitType(SessionCreateParams.SubmitType.PAY)
				.addLineItem(SessionCreateParams.LineItem.builder()
						.setQuantity(1L)
						.setPriceData(SessionCreateParams.LineItem.PriceData.builder()
								.setCurrency("eur")
								.setUnitAmount(payment.getAmountMinor())
								.setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
										.setName(description)
										.build())
								.build())
						.build())
				.build();
		try {
			Session session = Session.create(params, options(idempotencyKey));
			return checkoutResult(session);
		} catch (StripeException e) {
			throw new IllegalStateException("Stripe Checkout could not be created: " + e.getMessage(), e);
		}
	}

	@Override
	public CheckoutSessionResult retrieveCheckoutSession(String sessionId) {
		Session session = retrieveSession(sessionId);
		if (!"open".equals(session.getStatus())) {
			throw new IllegalStateException("Checkout is no longer open; payment confirmation may still be pending.");
		}
		return checkoutResult(session);
	}

	@Override
	public Session retrieveSession(String sessionId) {
		try {
			Session session = Session.retrieve(sessionId, options(null));
			if (session == null || !sessionId.equals(session.getId())) {
				throw new IllegalStateException("Stripe returned a different Checkout session.");
			}
			return session;
		} catch (StripeException e) {
			throw new IllegalStateException("Stripe Checkout could not be retrieved: " + e.getMessage(), e);
		}
	}

	private CheckoutSessionResult checkoutResult(Session session) {
		if (session.getId() == null || session.getId().isBlank()
				|| session.getUrl() == null || session.getUrl().isBlank()) {
			throw new IllegalStateException("Stripe returned an incomplete Checkout session.");
		}
		return new CheckoutSessionResult(session.getId(), session.getPaymentIntent(), session.getUrl());
	}

	@Override
	public Event constructWebhookEvent(String payload, String signatureHeader) {
		String webhookSecret = environment.getProperty("STRIPE_WEBHOOK_SECRET");
		if (webhookSecret == null || webhookSecret.isBlank()) {
			throw new IllegalStateException("STRIPE_WEBHOOK_SECRET is not configured.");
		}
		if (signatureHeader == null || signatureHeader.isBlank()) {
			throw new IllegalArgumentException("Stripe webhook signature is missing.");
		}
		try {
			return Webhook.constructEvent(payload, signatureHeader, webhookSecret);
		} catch (SignatureVerificationException e) {
			throw new IllegalArgumentException("Invalid Stripe webhook signature.", e);
		}
	}

	@Override
	public String createRefund(Payment payment, long amountMinor, String reason, long refundId) {
		if (payment.getStripePaymentIntentId() == null || payment.getStripePaymentIntentId().isBlank()) {
			throw new IllegalStateException("The successful payment has no Stripe PaymentIntent.");
		}
		RefundCreateParams.Builder builder = RefundCreateParams.builder()
				.setPaymentIntent(payment.getStripePaymentIntentId())
				.setAmount(amountMinor)
				.putMetadata("local_refund_id", Long.toString(refundId));
		if (reason != null && !reason.isBlank()) {
			builder.putMetadata("reason", reason);
		}
		try {
			com.stripe.model.Refund refund = com.stripe.model.Refund.create(builder.build(),
					options("refund-" + payment.getStripePaymentIntentId() + "-" + refundId));
			if (refund.getId() == null || refund.getId().isBlank()) {
				throw new IllegalStateException("Stripe returned a refund without an ID.");
			}
			return refund.getId();
		} catch (StripeException e) {
			throw new IllegalStateException("Stripe refund could not be created: " + e.getMessage(), e);
		}
	}

	@Override
	public com.stripe.model.Refund retrieveRefund(String stripeRefundId) {
		try {
			com.stripe.model.Refund refund = com.stripe.model.Refund.retrieve(stripeRefundId, options(null));
			if (refund == null || !stripeRefundId.equals(refund.getId())) {
				throw new IllegalStateException("Stripe returned a different refund.");
			}
			return refund;
		} catch (StripeException e) {
			throw new IllegalStateException("Stripe refund could not be retrieved: " + e.getMessage(), e);
		}
	}

	private RequestOptions options(String idempotencyKey) {
		String secretKey = environment.getProperty("STRIPE_SECRET_KEY");
		if (secretKey == null || secretKey.isBlank()) {
			throw new IllegalStateException("STRIPE_SECRET_KEY is not configured.");
		}
		RequestOptions.RequestOptionsBuilder builder = RequestOptions.builder().setApiKey(secretKey);
		if (idempotencyKey != null) builder.setIdempotencyKey(idempotencyKey);
		return builder.build();
	}
}
