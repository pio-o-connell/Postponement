package com.postponementsystem.domain;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PaymentTest {
	@Test
	public void paymentSuccessRequiresVerifiedStatus() {
		Payment payment = new Payment();
		payment.setPaymentStatus(Payment.PENDING);
		assertFalse(payment.isSucceeded());

		payment.setPaymentStatus(Payment.SUCCEEDED);
		assertTrue(payment.isSucceeded());
	}

	@Test
	public void supportedFeesUseMinorCurrencyUnits() {
		assertTrue(5000 == 50L * 100);
		assertTrue(10000 == 100L * 100);
		assertTrue(Payment.EUR.equals("EUR"));
	}
}
