package com.postponementsystem.controllers;

import static org.junit.Assert.*;

import java.lang.reflect.Proxy;
import java.security.Principal;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.postponementsystem.domain.Payment;
import com.postponementsystem.service.PaymentService;

public class PaymentControllerTest {
	private final Principal student = () -> "student";

	private PaymentService payments(Payment payment, AtomicReference<String> successUrl) {
		return (PaymentService) Proxy.newProxyInstance(PaymentService.class.getClassLoader(),
				new Class<?>[] { PaymentService.class }, (proxy, method, args) -> {
					if ("getObligation".equals(method.getName())) return payment;
					if ("confirmCheckoutReturn".equals(method.getName())) return false;
					if ("createCheckoutSession".equals(method.getName())) {
						successUrl.set((String) args[3]);
						return "https://checkout.stripe.com/test";
					}
					throw new UnsupportedOperationException(method.getName());
				});
	}

	private PaymentController controller(PaymentService service, MockEnvironment environment) {
		PaymentController controller = new PaymentController();
		ReflectionTestUtils.setField(controller, "paymentService", service);
		ReflectionTestUtils.setField(controller, "environment", environment);
		return controller;
	}

	@Test
	public void successPageRequiresOwnershipAndDoesNotConfirmPendingPayment() {
		Payment payment = new Payment();
		payment.setStudentId("other");
		PaymentController controller = controller(payments(payment, new AtomicReference<>()), new MockEnvironment());
		assertThrows(AccessDeniedException.class, () -> controller.success("MODULE", 1, "cs_test", student, new ModelMap()));
		payment.setStudentId("student");
		ModelMap model = new ModelMap();
		controller.success("MODULE", 1, "cs_test", student, model);
		assertEquals(Boolean.FALSE, model.get("verified"));
	}

	@Test
	public void successPageUsesTheAuthenticatedStudentAndReturnedSession() {
		Payment payment = new Payment();
		payment.setStudentId("student");
		AtomicReference<String> sessionId = new AtomicReference<>();
		PaymentService service = (PaymentService) Proxy.newProxyInstance(PaymentService.class.getClassLoader(),
				new Class<?>[] { PaymentService.class }, (proxy, method, args) -> {
					if ("getObligation".equals(method.getName())) return payment;
					if ("confirmCheckoutReturn".equals(method.getName())) {
						assertEquals("student", args[2]);
						sessionId.set((String) args[3]);
						return true;
					}
					throw new UnsupportedOperationException(method.getName());
				});
		ModelMap model = new ModelMap();
		controller(service, new MockEnvironment()).success("MODULE", 1, "cs_test", student, model);
		assertEquals("cs_test", sessionId.get());
		assertEquals(Boolean.TRUE, model.get("verified"));
	}

	@Test
	public void checkoutRejectsUnsafeBaseUrlBeforeContactingStripe() {
		AtomicReference<String> successUrl = new AtomicReference<>();
		PaymentController controller = controller(payments(null, successUrl),
				new MockEnvironment().withProperty("APP_BASE_URL", "https://example.test/?unexpected=1"));
		RedirectAttributesModelMap flash = new RedirectAttributesModelMap();
		assertEquals("redirect:/student/applications", controller.pay("MODULE", 1, student, flash));
		assertNull(successUrl.get());
		assertTrue(flash.getFlashAttributes().containsKey("message"));
	}

	@Test
	public void checkoutUsesConfiguredBaseUrl() {
		AtomicReference<String> successUrl = new AtomicReference<>();
		PaymentController controller = controller(payments(null, successUrl),
				new MockEnvironment().withProperty("APP_BASE_URL", "https://example.test/PostponementSystem/"));
		assertEquals("redirect:https://checkout.stripe.com/test",
				controller.pay("MODULE", 1, student, new RedirectAttributesModelMap()));
		assertEquals("https://example.test/PostponementSystem/student/payments/success?applicationType=MODULE&applicationId=1&session_id={CHECKOUT_SESSION_ID}",
				successUrl.get());
	}
}
