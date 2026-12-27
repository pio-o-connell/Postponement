package com.postponementsystem.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.postponementsystem.service.PaymentService;
import com.postponementsystem.service.StripeGateway;

@RestController
public class StripeWebhookController {
	private static final Logger logger = LoggerFactory.getLogger(StripeWebhookController.class);
	@Autowired
	private StripeGateway stripeGateway;
	@Autowired
	private PaymentService paymentService;

	@PostMapping("/webhooks/stripe")
	public ResponseEntity<String> receive(@RequestBody String payload,
			@RequestHeader(value = "Stripe-Signature", required = false) String signature) {
		com.stripe.model.Event event;
		try {
			event = stripeGateway.constructWebhookEvent(payload, signature);
		} catch (IllegalArgumentException e) {
			logger.warn("Stripe webhook signature or payload was rejected", e);
			return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("{\"received\":false}");
		} catch (RuntimeException e) {
			logger.error("Stripe webhook verification failed", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("{\"received\":false}");
		}
		try {
			paymentService.processVerifiedWebhook(event);
			return ResponseEntity.ok("{\"received\":true}");
		} catch (RuntimeException e) {
			logger.error("Stripe webhook processing failed for event {}", event.getId(), e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("{\"received\":false}");
		}
	}
}
