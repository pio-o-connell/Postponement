package com.postponementsystem.service;

import java.util.List;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import com.postponementsystem.domain.Payment;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import com.stripe.param.RefundCreateParams;

@Service
public class StripeGatewayImpl implements StripeGateway {
	private final Environment environment;

	public StripeGatewayImpl(Environment environment) {
		this.environment = environment;
		String secretKey = environment.getProperty("STRIPE_SECRET_KEY");
		if (secretKey != null && !secretKey.isBlank()) {
			Stripe.apiKey = secretKey;
		}
	}

	@Override
	public CheckoutSessionResult createCheckoutSession(Payment payment, String successUrl, String cancellationUrl) {
		String secretKey = environment.getProperty("STRIPE_SECRET_KEY");
		if (secretKey == null || secretKey.isBlank()) {
			throw new IllegalStateException("STRIPE_SECRET_KEY is not configured.");
		}
		Stripe.apiKey = secretKey;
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
			Session session = Session.create(params);
			return new CheckoutSessionResult(session.getId(),
					session.getPaymentIntent() == null ? null : session.getPaymentIntent(),
					session.getUrl());
		} catch (StripeException e) {
			throw new IllegalStateException("Stripe Checkout could not be created: " + e.getMessage(), e);
		}
	}

	@Override
	public Event constructWebhookEvent(String payload, String signatureHeader) {
		String webhookSecret = environment.getProperty("STRIPE_WEBHOOK_SECRET");
		if (webhookSecret == null || webhookSecret.isBlank()) {
			throw new IllegalStateException("STRIPE_WEBHOOK_SECRET is not configured.");
		}
		try {
			return Webhook.constructEvent(payload, signatureHeader, webhookSecret);
		} catch (Exception e) {
			throw new IllegalArgumentException("Invalid Stripe webhook signature.", e);
		}
	}

	@Override
	public String createRefund(Payment payment, long amountMinor, String reason) {
		String secretKey = environment.getProperty("STRIPE_SECRET_KEY");
		if (secretKey == null || secretKey.isBlank()) {
			throw new IllegalStateException("STRIPE_SECRET_KEY is not configured.");
		}
		Stripe.apiKey = secretKey;
		if (payment.getStripePaymentIntentId() == null || payment.getStripePaymentIntentId().isBlank()) {
			throw new IllegalStateException("The successful payment has no Stripe PaymentIntent.");
		}
		RefundCreateParams.Builder builder = RefundCreateParams.builder()
				.setPaymentIntent(payment.getStripePaymentIntentId())
				.setAmount(amountMinor);
		if (reason != null && !reason.isBlank()) {
			builder.putMetadata("reason", reason);
		}
		try {
			com.stripe.model.Refund refund = com.stripe.model.Refund.create(builder.build());
			return refund.getId();
		} catch (StripeException e) {
			throw new IllegalStateException("Stripe refund could not be created: " + e.getMessage(), e);
		}
	}
}
