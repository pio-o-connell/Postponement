package com.postponementsystem.controllers;

import java.security.Principal;
import java.net.URI;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.postponementsystem.domain.Payment;
import com.postponementsystem.domain.Refund;
import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.LecturerNotification;
import com.postponementsystem.domain.Mail;
import com.postponementsystem.repository.PaymentDAO;
import com.postponementsystem.repository.PostponementDAO;
import com.postponementsystem.service.PaymentService;
import com.postponementsystem.service.PostponementService;

@Controller
public class PaymentController {
	private static final Logger logger = LoggerFactory.getLogger(PaymentController.class);
	@Autowired
	private PaymentService paymentService;
	@Autowired
	private Environment environment;
	@Autowired
	private PaymentDAO paymentDAO;
	@Autowired
	private PostponementDAO postponementDAO;
	@Autowired
	private PostponementService postponementService;
	@Autowired
	private Mail mail;

	@RequestMapping(value = { "/student/payments/pay/{applicationType}/{applicationId}",
			"/student/payments/checkout/{applicationType}/{applicationId}" }, method = RequestMethod.POST)
	public String pay(@PathVariable String applicationType, @PathVariable long applicationId,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireStudent(principal);
		try {
			String baseUrl = baseUrl();
			String successUrl = baseUrl + "/student/payments/success"
					+ "?applicationType=" + applicationType + "&applicationId=" + applicationId
					+ "&session_id={CHECKOUT_SESSION_ID}";
			String cancellationUrl = baseUrl + "/student/payments/cancel"
					+ "?applicationType=" + applicationType + "&applicationId=" + applicationId;
			String checkoutUrl = paymentService.createCheckoutSession(applicationType, applicationId,
					principal.getName(), successUrl, cancellationUrl);
			return "redirect:" + checkoutUrl;
		} catch (RuntimeException e) {
			logger.error("Could not start Stripe checkout for application {} {}", applicationType, applicationId, e);
			redirectAttributes.addFlashAttribute("message", "Payment could not be started. Please try again or contact support.");
			return "redirect:/student/applications";
		}
	}

	@RequestMapping(value = "/student/payments/details/{applicationType}/{applicationId}", method = RequestMethod.GET)
	public String details(@PathVariable String applicationType, @PathVariable long applicationId,
			Principal principal, ModelMap model) {
		requireStudent(principal);
		Payment payment = paymentService.getObligation(applicationType, applicationId);
		if (payment == null) {
			throw new AccessDeniedException("You may only access your own payment.");
		}
		payment = paymentService.getForStudent(payment.getPaymentId(), principal.getName());
		model.addAttribute("payment", payment);
		model.addAttribute("attempts", paymentService.listAttempts(payment.getPaymentId(), principal.getName()));
		model.addAttribute("refunds", paymentService.listRefunds(payment.getPaymentId()));
		return "paymentDetails";
	}

	@RequestMapping(value = "/student/payments/success", method = RequestMethod.GET)
	public String success(@RequestParam String applicationType, @RequestParam long applicationId,
			@RequestParam(value = "session_id", required = false) String sessionId, Principal principal, ModelMap model) {
		requireStudent(principal);
		Payment payment = paymentService.getObligation(applicationType, applicationId);
		if (payment == null) {
			throw new AccessDeniedException("You may only access your own payment.");
		}
		payment = paymentService.getForStudent(payment.getPaymentId(), principal.getName());
		boolean verified = false;
		boolean verificationFailed = false;
		try {
			verified = paymentService.confirmCheckoutReturn(applicationType, applicationId, principal.getName(), sessionId);
		} catch (RuntimeException e) {
			logger.error("Could not verify Stripe checkout for application {} {}", applicationType, applicationId, e);
			verificationFailed = true;
		}
		payment = paymentService.getObligation(applicationType, applicationId);
		if (verified && (payment == null || !payment.isSucceeded())) {
			logger.error("Verified checkout has no successful persisted payment for application {} {}", applicationType, applicationId);
			verified = false;
			verificationFailed = true;
		}
		if (verified) {
			try {
				notifyLecturersAfterPayment(payment);
			} catch (RuntimeException e) {
				logger.error("Payment {} succeeded, but lecturer notifications require reconciliation",
						payment.getPaymentId(), e);
			}
		}
		model.addAttribute("payment", payment);
		model.addAttribute("verified", verified);
		model.addAttribute("verificationFailed", verificationFailed);
		model.addAttribute("applicationType", applicationType);
		model.addAttribute("applicationId", applicationId);
		return "paymentConfirmation";
	}

	private void notifyLecturersAfterPayment(Payment payment) {
		if (!paymentDAO.claimLecturerNotification(payment.getPaymentId())) return;
		String outcome = Payment.NOTIFICATION_FAILED;
		try {
			List<Integer> ids = new ArrayList<Integer>();
			if ("MODULE".equals(payment.getApplicationType())) {
				ids.add(Math.toIntExact(payment.getApplicationId()));
			} else if ("PROGRAMME".equals(payment.getApplicationType())) {
				for (Postponement postponement : postponementDAO.listPostponementDetailsByGroup(
						Math.toIntExact(payment.getApplicationId()))) {
					ids.add(postponement.getPosId());
				}
			} else {
				throw new IllegalStateException("Unknown application type for lecturer notification.");
			}
			List<LecturerNotification> notifications = postponementService.listLecturerNotifications(ids);
			if (notifications.isEmpty()) throw new IllegalStateException("No lecturers found for paid application.");
			boolean allSent = true;
			for (LecturerNotification notification : notifications) {
				try {
					mail.sendLecturerNotificationMail(notification);
				} catch (org.springframework.mail.MailException e) {
					logger.error("Could not notify lecturer {} for payment {}",
							notification.getLecturer().getLectId(), payment.getPaymentId(), e);
					allSent = false;
				}
			}
			if (allSent) outcome = Payment.NOTIFICATION_SENT;
		} finally {
			paymentDAO.finishLecturerNotification(payment.getPaymentId(), outcome);
		}
	}

	@RequestMapping(value = "/student/payments/cancel", method = RequestMethod.GET)
	public String cancel(@RequestParam String applicationType, @RequestParam long applicationId,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireStudent(principal);
		redirectAttributes.addFlashAttribute("message",
				"Checkout was left. Your application remains saved; check its payment status before retrying.");
		return "redirect:/student/applications";
	}

	@RequestMapping(value = "/admin/payments", method = RequestMethod.GET)
	public String register(
			@RequestParam(required = false) String studentId,
			@RequestParam(required = false) String applicationReference,
			@RequestParam(required = false) String applicationType,
			@RequestParam(required = false) String paymentStatus,
			@RequestParam(required = false) String refundStatus,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			ModelMap model) {
		Date fromDate = parseDate(from);
		Date toDate = parseDate(to);
		model.addAttribute("payments", paymentService.search(studentId, applicationReference, applicationType,
				paymentStatus, refundStatus, fromDate, toDate));
		model.addAttribute("totalCollectedMinor", paymentService.sumSuccessfulPayments());
		model.addAttribute("totalRefundedMinor", paymentService.sumRefunds());
		model.addAttribute("outstandingCount", paymentService.countOutstanding());
		model.addAttribute("failedCount", paymentService.countFailed());
		model.addAttribute("awaitingConfirmationCount", paymentService.countAwaitingConfirmation());
		model.addAttribute("filters", new String[] { studentId, applicationReference, applicationType,
				paymentStatus, refundStatus, from, to });
		return "paymentRegister";
	}

	@RequestMapping(value = "/admin/payments/{paymentId}", method = RequestMethod.GET)
	public String detail(@PathVariable long paymentId, ModelMap model) {
		Payment payment = paymentService.getPayment(paymentId);
		if (payment == null) throw new IllegalArgumentException("Payment does not exist.");
		model.addAttribute("payment", payment);
		model.addAttribute("attempts", paymentService.listAttempts(paymentId, payment.getStudentId()));
		model.addAttribute("refunds", paymentService.listRefunds(paymentId));
		return "paymentDetails";
	}

	@RequestMapping(value = "/admin/payments/{paymentId}/refund", method = RequestMethod.POST)
	public String refund(@PathVariable long paymentId,
			@RequestParam(required = false) String refundType,
			@RequestParam(required = false) Long amountMinor,
			@RequestParam String reason,
			Principal principal,
			RedirectAttributes redirectAttributes) {
		try {
			Payment payment = paymentService.getPayment(paymentId);
			if (payment == null) throw new IllegalArgumentException("Payment does not exist.");
			long refundAmount = "FULL".equalsIgnoreCase(refundType)
					|| amountMinor == null ? payment.getAmountMinor() : amountMinor;
			paymentService.initiateRefund(paymentId, refundAmount, reason);
			redirectAttributes.addFlashAttribute("message", "Refund submitted to Stripe.");
		} catch (RuntimeException e) {
			logger.error("Could not confirm refund for payment {}", paymentId, e);
			redirectAttributes.addFlashAttribute("message",
					"Refund could not be confirmed. Check the payment register and Stripe before retrying.");
		}
		return "redirect:/admin/payments/" + paymentId;
	}

	@RequestMapping(value = "/admin/payments/{paymentId}/attempts/{attemptId}/reconcile", method = RequestMethod.POST)
	public String reconcileCheckout(@PathVariable long paymentId, @PathVariable long attemptId,
			RedirectAttributes redirectAttributes) {
		try {
			boolean verified = paymentService.reconcileCheckout(paymentId, attemptId);
			redirectAttributes.addFlashAttribute("message", verified
					? "Payment confirmed with Stripe. Check lecturer notification status separately."
					: "Stripe has not confirmed a completed payment.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			logger.error("Could not reconcile attempt {} for payment {}", attemptId, paymentId, e);
			redirectAttributes.addFlashAttribute("message",
					"Payment could not be reconciled. Check the payment register and Stripe.");
		}
		return "redirect:/admin/payments/" + paymentId;
	}

	@RequestMapping(value = "/admin/payments/{paymentId}/refunds/{refundId}/reconcile", method = RequestMethod.POST)
	public String reconcileRefund(@PathVariable long paymentId, @PathVariable long refundId,
			@RequestParam(required = false) String stripeRefundId, RedirectAttributes redirectAttributes) {
		try {
			Refund refund = paymentService.reconcileRefund(paymentId, refundId, stripeRefundId);
			redirectAttributes.addFlashAttribute("message", "Verified refund status: " + refund.getRefundStatus());
		} catch (IllegalArgumentException | IllegalStateException e) {
			logger.error("Could not reconcile refund {} for payment {}", refundId, paymentId, e);
			redirectAttributes.addFlashAttribute("message",
					"Refund could not be reconciled. Check the payment register and Stripe before retrying.");
		}
		return "redirect:/admin/payments/" + paymentId;
	}

	@RequestMapping(value = "/admin/payments/{paymentId}/notification/resolve", method = RequestMethod.POST)
	public String resolveLecturerNotification(@PathVariable long paymentId, @RequestParam String resolution,
			@RequestParam(defaultValue = "false") boolean checkedDelivery, RedirectAttributes redirectAttributes) {
		try {
			paymentService.resolveLecturerNotification(paymentId, resolution, checkedDelivery);
			redirectAttributes.addFlashAttribute("message", "Lecturer notification status updated. No email was sent.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			logger.error("Could not resolve lecturer notification for payment {}", paymentId, e);
			redirectAttributes.addFlashAttribute("message", "Notification status could not be updated; check the claim and delivery evidence.");
		}
		return "redirect:/admin/payments/" + paymentId;
	}

	private String baseUrl() {
		String configured = environment.getProperty("APP_BASE_URL");
		boolean deployed = environment.getProperty("DYNO") != null && !environment.getProperty("DYNO").isBlank();
		if (configured == null || configured.isBlank()) {
			if (deployed) throw new IllegalStateException("APP_BASE_URL is required in deployment.");
			configured = "http://localhost:8080/PostponementSystem";
		}
		URI url;
		try {
			url = URI.create(configured);
		} catch (IllegalArgumentException e) {
			throw new IllegalStateException("Invalid APP_BASE_URL configuration.", e);
		}
		if (url.getHost() == null || url.getUserInfo() != null || url.getRawQuery() != null
				|| url.getRawFragment() != null || (!"https".equalsIgnoreCase(url.getScheme())
				&& (deployed || !"http".equalsIgnoreCase(url.getScheme())))) {
			throw new IllegalStateException("Invalid APP_BASE_URL configuration.");
		}
		return configured.replaceAll("/+$", "");
	}

	private Date parseDate(String value) {
		if (value == null || value.isBlank()) return null;
		try {
			return new SimpleDateFormat("yyyy-MM-dd").parse(value);
		} catch (ParseException e) {
			return null;
		}
	}

	private void requireStudent(Principal principal) {
		if (principal == null || principal.getName() == null) {
			throw new AccessDeniedException("An authenticated student account is required.");
		}
	}
}
