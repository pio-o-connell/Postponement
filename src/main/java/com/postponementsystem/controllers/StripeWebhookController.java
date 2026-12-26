package com.postponementsystem.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.postponementsystem.service.PaymentService;
import com.postponementsystem.service.StripeGateway;

@RestController
public class StripeWebhookController {
	@Autowired
	private StripeGateway stripeGateway;
	@Autowired
	private PaymentService paymentService;

	@PostMapping("/webhooks/stripe")
	public ResponseEntity<String> receive(@RequestBody String payload,
			@RequestHeader(value = "Stripe-Signature", required = false) String signature) {
		try {
			com.stripe.model.Event event = stripeGateway.constructWebhookEvent(payload, signature);
			paymentService.processVerifiedWebhook(event);
			return ResponseEntity.ok("{\"received\":true}");
		} catch (IllegalArgumentException e) {
			return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("{\"received\":false}");
		} catch (RuntimeException e) {
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("{\"received\":false}");
		}
	}
}
