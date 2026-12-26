package com.postponementsystem.controllers.rest;

import java.security.Principal;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.postponementsystem.domain.Payment;
import com.postponementsystem.service.PaymentService;

@RestController
@RequestMapping("/api/payments")
public class PaymentRestController {
	@Autowired
	private PaymentService paymentService;

	@GetMapping
	public List<Payment> listAll() {
		return paymentService.listAll();
	}

	@GetMapping("/mine")
	public List<Payment> mine(Principal principal) {
		return paymentService.listAll().stream()
				.filter(payment -> principal != null && payment.getStudentId().equals(principal.getName()))
				.toList();
	}

	@GetMapping("/{paymentId}")
	public Payment get(@PathVariable long paymentId, Principal principal) {
		if (principal != null) {
			boolean administrator = false;
			var authentication = org.springframework.security.core.context.SecurityContextHolder
					.getContext().getAuthentication();
			if (authentication != null) {
				administrator = authentication.getAuthorities().stream()
						.anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
			}
			if (!administrator) return paymentService.getForStudent(paymentId, principal.getName());
		}
		return paymentService.getPayment(paymentId);
	}

	@PostMapping("/{paymentId}/refund")
	public ResponseEntity<?> refund(@PathVariable long paymentId,
			@RequestParam long amountMinor,
			@RequestParam String reason) {
		return ResponseEntity.ok(paymentService.initiateRefund(paymentId, amountMinor, reason, 0));
	}
}
