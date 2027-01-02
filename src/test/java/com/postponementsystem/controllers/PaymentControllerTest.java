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
import com.postponementsystem.repository.PaymentDAO;
import com.postponementsystem.service.PaymentService;

public class PaymentControllerTest {
	private final Principal student = () -> "student";

	private PaymentService payments(Payment payment, AtomicReference<String> successUrl) {
		return (PaymentService) Proxy.newProxyInstance(PaymentService.class.getClassLoader(),
				new Class<?>[] { PaymentService.class }, (proxy, method, args) -> {
					if ("getObligation".equals(method.getName())) return payment;
					if ("getForStudent".equals(method.getName())) return ownedPayment(payment, (String) args[1]);
					if ("confirmCheckoutReturn".equals(method.getName())) return false;
					if ("createCheckoutSession".equals(method.getName())) {
						successUrl.set((String) args[3]);
						return "https://checkout.stripe.com/test";
					}
					throw new UnsupportedOperationException(method.getName());
				});
	}

	private Payment ownedPayment(Payment payment, String studentId) {
		if (!payment.getStudentId().equals(studentId)) throw new AccessDeniedException("Not the owner");
		return payment;
	}

	private PaymentController controller(PaymentService service, MockEnvironment environment) {
		PaymentController controller = new PaymentController();
		ReflectionTestUtils.setField(controller, "paymentService", service);
		ReflectionTestUtils.setField(controller, "environment", environment);
		ReflectionTestUtils.setField(controller, "paymentDAO", Proxy.newProxyInstance(PaymentDAO.class.getClassLoader(),
				new Class<?>[] { PaymentDAO.class }, (proxy, method, args) -> {
					if ("claimLecturerNotification".equals(method.getName())) return false;
					throw new UnsupportedOperationException(method.getName());
				}));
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
		assertEquals(Boolean.FALSE, model.get("verificationFailed"));
	}

	@Test
	public void successPageUsesTheAuthenticatedStudentAndReturnedSession() {
		Payment payment = new Payment();
		payment.setStudentId("student");
		AtomicReference<String> sessionId = new AtomicReference<>();
		PaymentService service = (PaymentService) Proxy.newProxyInstance(PaymentService.class.getClassLoader(),
				new Class<?>[] { PaymentService.class }, (proxy, method, args) -> {
					if ("getObligation".equals(method.getName())) return payment;
					if ("getForStudent".equals(method.getName())) return ownedPayment(payment, (String) args[1]);
					if ("confirmCheckoutReturn".equals(method.getName())) {
						assertEquals("student", args[2]);
						sessionId.set((String) args[3]);
						payment.setPaymentStatus(Payment.SUCCEEDED);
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
	public void verificationFailureDoesNotDisplaySuccess() {
		Payment payment = new Payment();
		payment.setStudentId("student");
		PaymentService service = (PaymentService) Proxy.newProxyInstance(PaymentService.class.getClassLoader(),
				new Class<?>[] { PaymentService.class }, (proxy, method, args) -> {
					if ("getObligation".equals(method.getName())) return payment;
					if ("getForStudent".equals(method.getName())) return ownedPayment(payment, (String) args[1]);
					if ("confirmCheckoutReturn".equals(method.getName())) throw new IllegalStateException("Stripe unavailable");
					throw new UnsupportedOperationException(method.getName());
				});
		ModelMap model = new ModelMap();
		controller(service, new MockEnvironment()).success("MODULE", 1, "cs_test", student, model);
		assertEquals(Boolean.FALSE, model.get("verified"));
		assertEquals(Boolean.TRUE, model.get("verificationFailed"));
		assertEquals(payment, model.get("payment"));
	}

	@Test
	public void successfulVerificationRequiresSuccessfulPersistedStatus() {
		Payment payment = new Payment();
		payment.setStudentId("student");
		PaymentService service = (PaymentService) Proxy.newProxyInstance(PaymentService.class.getClassLoader(),
				new Class<?>[] { PaymentService.class }, (proxy, method, args) -> {
					if ("getObligation".equals(method.getName())) return payment;
					if ("getForStudent".equals(method.getName())) return ownedPayment(payment, (String) args[1]);
					if ("confirmCheckoutReturn".equals(method.getName())) return true;
					throw new UnsupportedOperationException(method.getName());
				});
		ModelMap model = new ModelMap();
		controller(service, new MockEnvironment()).success("MODULE", 1, "cs_test", student, model);
		assertEquals(Boolean.FALSE, model.get("verified"));
		assertEquals(Boolean.TRUE, model.get("verificationFailed"));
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

	@Test
	public void checkoutUsesLocalAndDeployedReturnUrls() {
		AtomicReference<String> successUrl = new AtomicReference<>();
		AtomicReference<String> cancelUrl = new AtomicReference<>();
		PaymentService service = (PaymentService) Proxy.newProxyInstance(PaymentService.class.getClassLoader(),
				new Class<?>[] { PaymentService.class }, (proxy, method, args) -> {
					if ("createCheckoutSession".equals(method.getName())) {
						successUrl.set((String) args[3]);
						cancelUrl.set((String) args[4]);
						return "https://checkout.stripe.com/test";
					}
					throw new UnsupportedOperationException(method.getName());
				});
		for (MockEnvironment environment : new MockEnvironment[] {
				new MockEnvironment(),
				new MockEnvironment().withProperty("DYNO", "web.1")
						.withProperty("APP_BASE_URL", "https://example.test/PostponementSystem/") }) {
			String base = environment.getProperty("DYNO") == null
					? "http://localhost:8080/PostponementSystem" : "https://example.test/PostponementSystem";
			assertEquals("redirect:https://checkout.stripe.com/test",
					controller(service, environment).pay("MODULE", 1, student, new RedirectAttributesModelMap()));
			assertEquals(base + "/student/payments/success?applicationType=MODULE&applicationId=1&session_id={CHECKOUT_SESSION_ID}",
					successUrl.get());
			assertEquals(base + "/student/payments/cancel?applicationType=MODULE&applicationId=1", cancelUrl.get());
		}
	}
}
