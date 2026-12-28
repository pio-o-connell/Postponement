package com.postponementsystem.controllers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.security.Principal;
import java.util.Collections;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockServletContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mail.MailSendException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.ui.ModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.domain.Mail;
import com.postponementsystem.domain.Module;
import com.postponementsystem.domain.Student;
import com.postponementsystem.service.PostponementService;
import com.postponementsystem.service.GoogleDriveDocumentStorage;
import com.postponementsystem.service.ModuleService;
import com.postponementsystem.service.ProgrammeService;
import com.postponementsystem.service.StudentService;

public class PostponementControllerTest {

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	@Test
	public void driveDownloadChecksAuthorisationBeforeRetrievingDocument() throws Exception {
		final int[] reads = { 0 };
		GoogleDriveDocumentStorage drive = new GoogleDriveDocumentStorage(new MockEnvironment()) {
			@Override
			public boolean isEnabled() { return true; }
			@Override
			public InputStream open(String id) {
				reads[0]++;
				return new ByteArrayInputStream("test pdf".getBytes(StandardCharsets.UTF_8));
			}
		};
		PostponementService postponements = proxy(PostponementService.class, (proxy, method, args) -> {
			if ("getPostponement".equals(method.getName())) {
				return new Postponement(1, "STUDENT", "LECTURER", "PROG", "MODULE");
			}
			if ("getDriveFileId".equals(method.getName())) {
				return "test-file";
			}
			throw new AssertionError("Unexpected call: " + method.getName());
		});
		PostponementController controller = new PostponementController();
		ReflectionTestUtils.setField(controller, "postponementService", postponements);
		ReflectionTestUtils.setField(controller, "driveStorage", drive);
		try {
			SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
					"OTHER", "unused", AuthorityUtils.createAuthorityList("ROLE_USER")));
			MockHttpServletRequest request = new MockHttpServletRequest();
			request.setUserPrincipal(principal("OTHER"));
			try {
				controller.downloadWithdrawalForm(1, request, new MockHttpServletResponse());
				fail("Expected access denial");
			} catch (AccessDeniedException expected) {
				assertEquals(0, reads[0]);
			}

			SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
					"STUDENT", "unused", AuthorityUtils.createAuthorityList("ROLE_USER")));
			request.setUserPrincipal(principal("STUDENT"));
			MockHttpServletResponse response = new MockHttpServletResponse();
			controller.downloadWithdrawalForm(1, request, response);
			assertEquals("test pdf", response.getContentAsString());
			assertEquals("application/pdf", response.getContentType());
			assertEquals(1, reads[0]);
		} finally {
			SecurityContextHolder.clearContext();
		}
	}

	@Test
	public void studentCannotSubmitForAnotherStudent() {
		PostponementController controller = new PostponementController();
		Postponement postponement = new Postponement();
		postponement.setStudentId("R0004444");
		try {
			controller.displayModulePostponementPage1(postponement,
					new BeanPropertyBindingResult(postponement, "postponement"), principal("R0020934"), new ModelMap());
			fail("Expected student ownership rejection");
		} catch (AccessDeniedException expected) {
			assertTrue(expected.getMessage().contains("own postponements"));
		}
	}

	@Test
	public void failedSubmissionsReturnErrorWithoutSendingMail() throws IOException {
		final int[] calls = new int[1];
		PostponementService postponements = proxy(PostponementService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
				if (method.getName().startsWith("submit")) {
					calls[0]++;
					throw new IOException("Controlled document failure");
				}
				throw new AssertionError("Unexpected call: " + method.getName());
			}
		});
		final Student student = new Student("R0004444", "Test", "Student", "test@example.test");
		StudentService students = proxy(StudentService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				return student;
			}
		});
		ModuleService modules = proxy(ModuleService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				return new Module("COMP8040", 24248, "Module", "L001", "S1");
			}
		});
		RecordingMail mail = new RecordingMail();
		PostponementController controller = new PostponementController();
		ReflectionTestUtils.setField(controller, "postponementService", postponements);
		ReflectionTestUtils.setField(controller, "studentService", students);
		ReflectionTestUtils.setField(controller, "moduleService", modules);
		ReflectionTestUtils.setField(controller, "programmeService", programmeServiceReturning("KCMSD_Y5"));
		ReflectionTestUtils.setField(controller, "mail", mail);
		final String root = temporaryFolder.newFolder().getAbsolutePath();
		ReflectionTestUtils.setField(controller, "servletContext", new MockServletContext() {
			@Override
			public String getRealPath(String path) {
				return root;
			}
		});
		MockMultipartFile document = pdfDocument();
		Postponement module = new Postponement();
		module.setStudentId("R0004444");
		module.setCrn(24248);
		module.setReason("Illness");
		ModelMap moduleModel = new ModelMap();
		assertEquals("displayError", controller.displayModulePostponementPage2(module, document,
				new BeanPropertyBindingResult(module, "postponement"), principal("R0004444"), moduleModel,
				new RedirectAttributesModelMap(), "PAY_LATER"));
		assertTrue(moduleModel.containsKey("message"));

		Postponement programme = new Postponement();
		programme.setStudentId("R0004444");
		programme.setReason("Illness");
		ModelMap programmeModel = new ModelMap();
		assertEquals("displayError", controller.displayProgrammePostponementPage2(programme, document,
				new BeanPropertyBindingResult(programme, "postponement"), principal("R0004444"), programmeModel,
				new RedirectAttributesModelMap(), "PAY_LATER"));
		assertTrue(programmeModel.containsKey("message"));
		assertEquals(2, calls[0]);
		assertFalse(mail.sent);
	}

	@Test
	public void decisionRequiresAuthenticatedUserAndPassesReasonToService() {
		final Object[][] decision = new Object[1][];
		PostponementService service = proxy(PostponementService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				if ("decidePostponement".equals(method.getName())) {
					decision[0] = args;
					return null;
				}
				if ("getPostponement".equals(method.getName())) {
					return new Postponement(1, "R0004444", "L002", "KCLDC_Y4", "COMP8038");
				}
				if ("listPostponements".equals(method.getName())) {
					return Collections.emptyList();
				}
				throw new AssertionError("Unexpected call: " + method.getName());
			}
		});
		PostponementController controller = new PostponementController();
		ReflectionTestUtils.setField(controller, "postponementService", service);
		for (Principal principal : new Principal[] { null }) {
			try {
				controller.decidePostponement(1, "Rejected", "reason", principal, new ModelMap(),
						new RedirectAttributesModelMap());
				fail("Expected access denial");
			} catch (AccessDeniedException expected) {
				assertEquals(null, decision[0]);
			}
		}
		assertEquals("redirect:/lecturer/pending", controller.decidePostponement(1, "Rejected", "reason",
				principal("L001"), new ModelMap(), new RedirectAttributesModelMap()));
		assertEquals("L001", decision[0][1]);
		assertEquals("Rejected", decision[0][2]);
		assertEquals("reason", decision[0][3]);

		RedirectAttributesModelMap blankReason = new RedirectAttributesModelMap();
		decision[0] = null;
		assertEquals("redirect:/admin/postponement/modify/id/1", controller.decidePostponement(1, "Rejected", "  ",
				principal("L001"), new ModelMap(), blankReason));
		assertEquals(null, decision[0]);
		assertTrue(blankReason.getFlashAttributes().get("message").toString().contains("reason is required"));
	}

	@Test
	public void notificationFailureReportsThatTheSubmissionWasSaved() throws IOException {
		final int[] submissions = new int[1];
		PostponementService postponements = proxy(PostponementService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				if ("submitProgrammePostponement".equals(method.getName())) {
					submissions[0]++;
					return new java.util.ArrayList<Integer>(Collections.singletonList(1));
				}
				if ("listPostponementsByStudent".equals(method.getName())) {
					return Collections.singletonList(new Postponement());
				}
				if ("listLecturerNotifications".equals(method.getName())) {
					return Collections.emptyList();
				}
				throw new AssertionError("Unexpected call: " + method.getName());
			}
		});
		StudentService students = proxy(StudentService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				return new Student("R0004444", "Test", "Student", "test@example.test");
			}
		});
		final String root = temporaryFolder.newFolder().getAbsolutePath();
		PostponementController controller = new PostponementController();
		ReflectionTestUtils.setField(controller, "postponementService", postponements);
		ReflectionTestUtils.setField(controller, "studentService", students);
		ReflectionTestUtils.setField(controller, "programmeService", programmeServiceReturning("KCMSD_Y5"));
		ReflectionTestUtils.setField(controller, "mail", new Mail() {
			@Override
			public void sendProgrammePostponementMail(String name, String id, String programme) {
				throw new MailSendException("Controlled SMTP failure");
			}
		});
		ReflectionTestUtils.setField(controller, "servletContext", new MockServletContext() {
			@Override
			public String getRealPath(String path) {
				return root;
			}
		});
		Postponement postponement = new Postponement();
		postponement.setStudentId("R0004444");
		postponement.setReason("Illness");
		ModelMap model = new ModelMap();
		RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();
		MockMultipartFile document = pdfDocument();
		assertEquals("redirect:/student/applications", controller.displayProgrammePostponementPage2(postponement, document,
				new BeanPropertyBindingResult(postponement, "postponement"), principal("R0004444"), model, redirect, "PAY_LATER"));
		assertEquals(1, submissions[0]);
		assertTrue(redirect.getFlashAttributes().get("message").toString().contains("saved"));
		assertTrue(redirect.getFlashAttributes().get("message").toString().contains("notification"));
	}

	@Test
	public void unpaidSubmissionDoesNotNotifyLecturers() throws IOException {
		final java.util.List<String> notified = new java.util.ArrayList<String>();
		PostponementService postponements = proxy(PostponementService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				if ("submitProgrammePostponement".equals(method.getName())) {
					return new java.util.ArrayList<Integer>(Collections.singletonList(1));
				}
				if ("listLecturerNotifications".equals(method.getName())) {
					return java.util.Arrays.asList(
							new com.postponementsystem.domain.LecturerNotification(
									new Lecturer("L001", "Ann", "Lee", "ann@example.test"), "R0004444", "Test Student",
									"PROGRAMME", "KCMSD_Y5", new java.util.Date()),
							new com.postponementsystem.domain.LecturerNotification(
									new Lecturer("L002", "Bo", "Kay", "bo@example.test"), "R0004444", "Test Student",
									"PROGRAMME", "KCMSD_Y5", new java.util.Date()));
				}
				throw new AssertionError("Unexpected call: " + method.getName());
			}
		});
		StudentService students = proxy(StudentService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				return new Student("R0004444", "Test", "Student", "test@example.test");
			}
		});
		final String root = temporaryFolder.newFolder().getAbsolutePath();
		PostponementController controller = new PostponementController();
		ReflectionTestUtils.setField(controller, "postponementService", postponements);
		ReflectionTestUtils.setField(controller, "studentService", students);
		ReflectionTestUtils.setField(controller, "programmeService", programmeServiceReturning("KCMSD_Y5"));
		ReflectionTestUtils.setField(controller, "mail", new Mail() {
			@Override
			public void sendProgrammePostponementMail(String name, String id, String programme) {
			}

			@Override
			public void sendLecturerNotificationMail(com.postponementsystem.domain.LecturerNotification notification) {
				String email = notification.getLecturer().getEmail();
				notified.add(email);
				if (email.startsWith("ann")) {
					throw new MailSendException("Controlled SMTP failure");
				}
			}
		});
		ReflectionTestUtils.setField(controller, "servletContext", new MockServletContext() {
			@Override
			public String getRealPath(String path) {
				return root;
			}
		});
		Postponement postponement = new Postponement();
		postponement.setStudentId("R0004444");
		postponement.setReason("Illness");
		RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();
		assertEquals("redirect:/student/applications", controller.displayProgrammePostponementPage2(postponement,
				pdfDocument(), new BeanPropertyBindingResult(postponement, "postponement"), principal("R0004444"),
				new ModelMap(), redirect, "PAY_LATER"));
		assertTrue("Unpaid applications must not notify lecturers", notified.isEmpty());
	}

	@Test
	public void rejectsFakePdfContentBeforeCreatingSubmission() throws IOException {
		final int[] submissions = new int[1];
		PostponementService postponements = proxy(PostponementService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				if ("submitProgrammePostponement".equals(method.getName())) {
					submissions[0]++;
				}
				throw new AssertionError("Submission should be rejected before persistence.");
			}
		});
		StudentService students = proxy(StudentService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				return new Student("R0004444", "Test", "Student", "test@example.test");
			}
		});
		PostponementController controller = new PostponementController();
		ReflectionTestUtils.setField(controller, "postponementService", postponements);
		ReflectionTestUtils.setField(controller, "studentService", students);
		ReflectionTestUtils.setField(controller, "programmeService", programmeServiceReturning("KCMSD_Y5"));
		ReflectionTestUtils.setField(controller, "moduleService", moduleServiceStub());
		ReflectionTestUtils.setField(controller, "mail", new RecordingMail());
		ReflectionTestUtils.setField(controller, "servletContext", new MockServletContext() {
			@Override
			public String getRealPath(String path) {
				return temporaryFolder.getRoot().getAbsolutePath();
			}
		});
		Postponement postponement = new Postponement();
		postponement.setStudentId("R0004444");
		postponement.setReason("Illness");
		ModelMap model = new ModelMap();
		MockMultipartFile spoofedPdf = new MockMultipartFile("file", "form.pdf",
				"application/pdf", "not a PDF".getBytes(StandardCharsets.US_ASCII));

		assertEquals("newProgrammePostponementPage2", controller.displayProgrammePostponementPage2(postponement, spoofedPdf,
				new BeanPropertyBindingResult(postponement, "postponement"), principal("R0004444"), model,
				new RedirectAttributesModelMap(), "PAY_LATER"));
		assertEquals(0, submissions[0]);
	}

	@Test
	public void mvcAcceptsMultipartSubmissionAndPostDecisionButNotLegacyGetDecisions() throws Exception {
		final int[] submissions = new int[1];
		final int[] decisions = new int[1];
		final java.util.List<String> checkouts = new java.util.ArrayList<String>();
		PostponementService postponements = proxy(PostponementService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				if ("submitModulePostponement".equals(method.getName())) {
					submissions[0]++;
					return 1;
				}
				if ("submitProgrammePostponement".equals(method.getName())) {
					submissions[0]++;
					return new java.util.ArrayList<Integer>(Collections.singletonList(1));
				}
				if ("decidePostponement".equals(method.getName())) {
					decisions[0]++;
					return null;
				}
				if ("getPostponement".equals(method.getName())) {
					Postponement postponement = new Postponement(1, "R0004444", "L001", "KCMSD_Y5", "COMP8040");
					postponement.setGroupId(99);
					return postponement;
				}
				if ("listPostponements".equals(method.getName()) || "listPostponementsByStudent".equals(method.getName())
						|| "listLecturerNotifications".equals(method.getName())) {
					return Collections.emptyList();
				}
				throw new AssertionError("Unexpected call: " + method.getName());
			}
		});
		StudentService students = proxy(StudentService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				return new Student("R0004444", "Test", "Student", "test@example.test");
			}
		});
		ModuleService modules = moduleServiceStub();
		final String root = temporaryFolder.newFolder().getAbsolutePath();
		PostponementController controller = new PostponementController();
		ReflectionTestUtils.setField(controller, "postponementService", postponements);
		ReflectionTestUtils.setField(controller, "studentService", students);
		ReflectionTestUtils.setField(controller, "moduleService", modules);
		ReflectionTestUtils.setField(controller, "programmeService", programmeServiceReturning("KCMSD_Y5"));
		ReflectionTestUtils.setField(controller, "mail", new RecordingMail());
		ReflectionTestUtils.setField(controller, "paymentController", new PaymentController() {
			@Override public String pay(String type, long id, Principal principal,
					org.springframework.web.servlet.mvc.support.RedirectAttributes redirect) {
				checkouts.add(type + "-" + id);
				return "redirect:https://checkout.stripe.test/session";
			}
		});
		ReflectionTestUtils.setField(controller, "servletContext", new MockServletContext() {
			@Override
			public String getRealPath(String path) {
				return root;
			}
		});
		InternalResourceViewResolver resolver = new InternalResourceViewResolver();
		resolver.setPrefix("/WEB-INF/jsp/");
		resolver.setSuffix(".jsp");
		MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).setViewResolvers(resolver).build();
		for (String choice : new String[] { "", "invalid" }) {
			assertEquals("newModulePostponementPage2", mvc.perform(multipart("/admin/postponement/addModulePostponementPage2")
					.file(pdfDocument()).param("studentId", "R0004444").param("crn", "24248")
					.param("reason", "Illness").param("paymentChoice", choice).principal(principal("R0004444")))
					.andReturn().getModelAndView().getViewName());
			assertEquals("newProgrammePostponementPage2", mvc.perform(multipart("/admin/postponement/addProgrammePostponementPage2")
					.file(pdfDocument()).param("studentId", "R0004444").param("reason", "Illness")
					.param("paymentChoice", choice).principal(principal("R0004444")))
					.andReturn().getModelAndView().getViewName());
		}
		assertEquals(0, submissions[0]);
		assertEquals(302, mvc.perform(multipart("/admin/postponement/addModulePostponementPage2")
				.file(pdfDocument())
				.param("studentId", "R0004444").param("crn", "24248").param("reason", "Illness")
				.param("paymentChoice", "PAY_LATER")
				.principal(principal("R0004444")))
				.andReturn().getResponse().getStatus());
		assertEquals(1, submissions[0]);
		assertEquals("redirect:/student/applications", mvc.perform(multipart("/admin/postponement/addProgrammePostponementPage2")
				.file(pdfDocument(5242880))
				.param("studentId", "R0004444").param("reason", "Illness")
				.param("paymentChoice", "PAY_LATER")
				.principal(principal("R0004444")))
				.andReturn().getModelAndView().getViewName());
		assertEquals(2, submissions[0]);
		assertTrue(checkouts.isEmpty());
		assertEquals("newModulePostponementPage2", mvc.perform(multipart("/admin/postponement/addModulePostponementPage2")
				.file(pdfDocument(5242881))
				.param("studentId", "R0004444").param("crn", "24248").param("reason", "Illness")
				.param("paymentChoice", "PAY_LATER")
				.principal(principal("R0004444")))
				.andReturn().getModelAndView().getViewName());
		assertEquals(2, submissions[0]);
		assertEquals("redirect:https://checkout.stripe.test/session", mvc.perform(
				multipart("/admin/postponement/addModulePostponementPage2").file(pdfDocument())
					.param("studentId", "R0004444").param("crn", "24248").param("reason", "Illness")
					.param("paymentChoice", "PAY_NOW").principal(principal("R0004444")))
				.andReturn().getModelAndView().getViewName());
		assertEquals("redirect:https://checkout.stripe.test/session", mvc.perform(
				multipart("/admin/postponement/addProgrammePostponementPage2").file(pdfDocument())
					.param("studentId", "R0004444").param("reason", "Illness")
					.param("paymentChoice", "PAY_NOW").principal(principal("R0004444")))
				.andReturn().getModelAndView().getViewName());
		assertEquals(java.util.Arrays.asList("MODULE-1", "PROGRAMME-99"), checkouts);
		assertEquals(4, submissions[0]);
		assertEquals(302, mvc.perform(post("/admin/postponement/modify/id/1/decision")
				.principal(principal("L001")).param("approval", "Rejected").param("rejectionReason", "reason"))
				.andReturn().getResponse().getStatus());
		assertEquals(1, decisions[0]);
		assertEquals(404, mvc.perform(get("/admin/postponement/modify/id/1/approval/True"))
				.andReturn().getResponse().getStatus());
		assertEquals(404, mvc.perform(get("/admin/postponement/listall/COMP8040/R0004444"))
				.andReturn().getResponse().getStatus());
		assertEquals(1, decisions[0]);
	}

	@Test
	public void submittedFormFieldsCannotSetLecturerAssignmentOrDecision() throws Exception {
		final Object[][] submitted = new Object[1][];
		PostponementService postponements = proxy(PostponementService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				if ("submitModulePostponement".equals(method.getName())) {
					submitted[0] = args;
					return 1;
				}
				if ("listLecturerNotifications".equals(method.getName())) {
					return Collections.emptyList();
				}
				throw new AssertionError("Unexpected call: " + method.getName());
			}
		});
		StudentService students = proxy(StudentService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				return new Student("R0004444", "Test", "Student", "test@example.test");
			}
		});
		final String root = temporaryFolder.newFolder().getAbsolutePath();
		PostponementController controller = new PostponementController();
		ReflectionTestUtils.setField(controller, "postponementService", postponements);
		ReflectionTestUtils.setField(controller, "studentService", students);
		ReflectionTestUtils.setField(controller, "moduleService", moduleServiceStub());
		ReflectionTestUtils.setField(controller, "mail", new RecordingMail());
		ReflectionTestUtils.setField(controller, "servletContext", new MockServletContext() {
			@Override
			public String getRealPath(String path) {
				return root;
			}
		});
		MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).build();
		mvc.perform(multipart("/admin/postponement/addModulePostponementPage2").file(pdfDocument())
				.param("studentId", "R0004444").param("crn", "24248").param("reason", "Illness")
				.param("paymentChoice", "PAY_LATER")
				.param("lectId", "L003").param("approval", "True").param("decisionLecturerId", "L003")
				.principal(principal("R0004444")));
		assertEquals("R0004444", submitted[0][0]);
		assertEquals("Illness", submitted[0][3]);
		org.springframework.web.bind.WebDataBinder binder = new org.springframework.web.bind.WebDataBinder(new Postponement(), "postponement");
		controller.restrictBoundFields(binder);
		assertFalse(java.util.Arrays.asList(binder.getAllowedFields()).contains("lectId"));
		assertFalse(java.util.Arrays.asList(binder.getAllowedFields()).contains("approval"));
		assertFalse(java.util.Arrays.asList(binder.getAllowedFields()).contains("decisionLecturerId"));
	}

	private ModuleService moduleServiceStub() {
		return proxy(ModuleService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				if (List.class.isAssignableFrom(method.getReturnType())) {
					return Collections.emptyList();
				}
				return new Module("COMP8040", 24248, "Module", "L001", "S1");
			}
		});
	}

	private ProgrammeService programmeServiceReturning(final String programmeId) {
		return proxy(ProgrammeService.class, new InvocationHandler() {
			public Object invoke(Object proxy, Method method, Object[] args) {
				if ("getStudentProgrammeId".equals(method.getName())) {
					return programmeId;
				}
				throw new AssertionError("Unexpected call: " + method.getName());
			}
		});
	}

	private Principal principal(final String username) {
		return new Principal() {
			public String getName() {
				return username;
			}
		};
	}

	private MockMultipartFile pdfDocument() {
		return new MockMultipartFile("file", "form.pdf", "application/pdf",
				"%PDF-1.4\n%%EOF".getBytes(StandardCharsets.US_ASCII));
	}

	private MockMultipartFile pdfDocument(int size) {
		byte[] document = new byte[size];
		byte[] header = "%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII);
		byte[] trailer = "%%EOF".getBytes(StandardCharsets.US_ASCII);
		System.arraycopy(header, 0, document, 0, header.length);
		System.arraycopy(trailer, 0, document, size - trailer.length, trailer.length);
		return new MockMultipartFile("file", "form.pdf", "application/pdf", document);
	}

	private <T> T proxy(Class<T> type, InvocationHandler handler) {
		return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler));
	}

	private static class RecordingMail extends Mail {
		private boolean sent;

		@Override
		public void sendModulePostponementMail(String name, String id, String module, int crn) {
			sent = true;
		}

		@Override
		public void sendProgrammePostponementMail(String name, String id, String programme) {
			sent = true;
		}
	}
}
