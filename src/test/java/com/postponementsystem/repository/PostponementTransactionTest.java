package com.postponementsystem.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.junit.Rule;
import org.junit.Test;
import org.junit.After;
import org.junit.Before;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.springframework.aop.framework.Advised;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.AuthorityUtils;

import com.postponementsystem.exceptions.InvalidPostponementStateException;
import com.postponementsystem.service.PostponementServiceImpl;
import com.postponementsystem.service.GoogleDriveDocumentStorage;
import com.postponementsystem.repository.PaymentDAO;
import com.postponementsystem.domain.Payment;
import com.postponementsystem.domain.PaymentAttempt;
import com.postponementsystem.service.PaymentService;
import com.stripe.Stripe;
import com.stripe.net.ApiResource;
import com.stripe.model.Event;
import com.github.springtestdbunit.DbUnitTestExecutionListener;
import com.github.springtestdbunit.annotation.DatabaseOperation;
import com.github.springtestdbunit.annotation.DatabaseSetup;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration({ "classpath:test-repository-context.xml" })
@TestExecutionListeners({ DependencyInjectionTestExecutionListener.class,
		DbUnitTestExecutionListener.class })
public class PostponementTransactionTest {

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	@Autowired
	private ApplicationContext applicationContext;

	@Autowired
	private DataSource dataSource;
	@Autowired
	private PaymentDAO payments;
	@Autowired
	private PaymentService paymentService;

	private void markModulePaid(int id) {
		Payment payment = payments.findByApplication("MODULE", id);
		if (payment == null) payment = payments.createObligation("MODULE", id, "R0004444", 5000);
		payments.markPaymentSucceeded(payment, "pi_test_module_" + id);
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void latePaymentsDoNotReopenWithdrawnOrDecidedApplications() {
		PostponementDAO dao = applicationContext.getBean(PostponementDAO.class);
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		for (String state : new String[] { "Withdrawn", "True", "Rejected" }) {
			int id = dao.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
			Payment payment = payments.createObligation("MODULE", id, "R0004444", 5000);
			PaymentAttempt attempt = payments.reserveAttempt(payment.getPaymentId());
			String session = "cs_late_" + attempt.getAttemptId();
			payments.attachSession(attempt.getAttemptId(), session);
			dao.updatePostponement(id, state);
			try {
				paymentService.createCheckoutSession("MODULE", id, "R0004444", "https://example.test/success",
						"https://example.test/cancel");
				fail("A non-pending application must not start checkout.");
			} catch (IllegalStateException expected) {
				assertEquals("This application is no longer available for payment.", expected.getMessage());
			}
			String json = "{\"id\":\"evt_late_" + attempt.getAttemptId() + "\",\"object\":\"event\","
					+ "\"api_version\":\"" + Stripe.API_VERSION + "\",\"type\":\"checkout.session.completed\","
					+ "\"data\":{\"object\":{\"object\":\"checkout.session\",\"id\":\"" + session
					+ "\",\"status\":\"complete\",\"payment_status\":\"paid\",\"currency\":\"eur\",\"amount_total\":5000,"
					+ "\"payment_intent\":\"pi_" + attempt.getAttemptId() + "\",\"metadata\":{\"payment_id\":\""
					+ payment.getPaymentId() + "\",\"application_id\":\"" + id
					+ "\",\"application_type\":\"MODULE\",\"student_id\":\"R0004444\"}}}}";
			paymentService.processVerifiedWebhook(ApiResource.GSON.fromJson(json, Event.class));
			assertEquals(state, jdbc.queryForObject("select Approved from postponements where Pos_ID=?", String.class, id));
			assertTrue(payments.findById(payment.getPaymentId()).isSucceeded());
		}
	}

	@Before
	public void authenticateAssignedLecturer() {
		setAuthentication("L001", "ROLE_LECTURER");
	}

	@After
	public void clearAuthentication() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void successfulSubmissionAndApprovalCommit() {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl",
				PostponementServiceImpl.class);

		int id = service.createModulePostponementGetId("R0004444", "COMP8040", 24248);
		markModulePaid(id);

		assertEquals("R0004444", new JdbcTemplate(dataSource).queryForObject(
				"select Student_ID from postponements where Pos_ID=?", String.class, id));

		service.decidePostponement(id, "L001", "True");
		assertEquals("True", new JdbcTemplate(dataSource).queryForObject(
				"select Approved from postponements where Pos_ID=?", String.class, id));
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void laterSubmissionFailureRollsBackEarlierInsert() {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl",
				PostponementServiceImpl.class);
		PostponementDAO realDao = applicationContext.getBean("postponementJpaRepository", PostponementDAO.class);
		PostponementDAO failingDao = failingDao(realDao, 1);
		setServiceDao(service, failingDao);

		try {
			service.createProgrammePostponement("R0020934", "KCLDC_Y4");
			fail("Expected injected submission failure");
		} catch (IllegalStateException expected) {
			// Expected controlled failure.
		} finally {
			setServiceDao(service, realDao);
		}

		assertEquals(Integer.valueOf(0), new JdbcTemplate(dataSource).queryForObject(
				"select count(*) from postponements where Student_ID=?", Integer.class, "R0020934"));
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void statusUpdateFailureRollsBackDecision() {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl",
				PostponementServiceImpl.class);
		PostponementDAO realDao = applicationContext.getBean("postponementJpaRepository", PostponementDAO.class);
		int id = realDao.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		markModulePaid(id);
		PostponementDAO failingDao = failingStatusUpdateDao(realDao);
		setServiceDao(service, failingDao);

		try {
			service.decidePostponement(id, "L001", "True");
			fail("Expected injected status failure");
		} catch (IllegalStateException expected) {
			// The service proxy must roll back the real status write.
		} finally {
			setServiceDao(service, realDao);
		}

		assertEquals("False", new JdbcTemplate(dataSource).queryForObject(
				"select Approved from postponements where Pos_ID=?", String.class, id));
		assertNull(realDao.getPostponement(id).getDecisionLecturerId());
		assertNull(realDao.getPostponement(id).getRejectionReason());
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void duplicateDecisionAndWrongLecturerAreRejected() {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl",
				PostponementServiceImpl.class);
		PostponementDAO realDao = applicationContext.getBean("postponementJpaRepository", PostponementDAO.class);
		int id = realDao.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		markModulePaid(id);

		setAuthentication("L002", "ROLE_LECTURER");
		try {
			service.decidePostponement(id, "L002", "Rejected");
			fail("Expected unassigned lecturer rejection");
		} catch (InvalidPostponementStateException expected) {
			assertTrue(expected.getMessage().contains("not authorised"));
		}
		assertEquals("False", realDao.getPostponement(id).getApproval());
		setAuthentication("L001", "ROLE_LECTURER");
		service.decidePostponement(id, "L001", "True");

		try {
			service.decidePostponement(id, "L001", "Rejected");
			fail("Expected duplicate decision rejection");
		} catch (InvalidPostponementStateException expected) {
			// Expected.
		}

		try {
			service.decidePostponement(id, "L002", "Rejected");
			fail("Expected wrong lecturer rejection");
		} catch (InvalidPostponementStateException expected) {
			// Expected.
		}

		assertEquals("True", new JdbcTemplate(dataSource).queryForObject(
				"select Approved from postponements where Pos_ID=?", String.class, id));
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void programmeSubmissionCommitsEveryRecordAndDocument() throws IOException {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl", PostponementServiceImpl.class);
		Path directory = temporaryFolder.newFolder().toPath();
		byte[] document = "test document".getBytes(StandardCharsets.UTF_8);
		ArrayList<Integer> ids = service.submitProgrammePostponement("R0020934", "KCLDC_Y4", document, directory);

		assertEquals(2, ids.size());
		for (Integer id : ids) {
			assertEquals("R0020934", new JdbcTemplate(dataSource).queryForObject(
					"select Student_ID from postponements where Pos_ID=?", String.class, id));
			assertEquals("test document", new String(Files.readAllBytes(directory.resolve(id + ".pdf")), StandardCharsets.UTF_8));
		}
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void driveReferencesCommitAndUploadedFilesAreRemovedOnRollback() throws Exception {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl", PostponementServiceImpl.class);
		Object target = ((Advised) service).getTargetSource().getTarget();
		Object original = ReflectionTestUtils.getField(target, "driveStorage");
		FakeDrive drive = new FakeDrive();
		ReflectionTestUtils.setField(target, "driveStorage", drive);
		try {
			byte[] document = "test document".getBytes(StandardCharsets.UTF_8);
			int id = service.submitModulePostponement("R0004444", "COMP8040", 24248, document, null);
			String fileId = new JdbcTemplate(dataSource).queryForObject(
					"select Drive_File_ID from postponements where Pos_ID=?", String.class, id);
			assertEquals("file-1", fileId);
			assertArrayEquals(document, drive.open(fileId).readAllBytes());

			drive.failOnUpload = 3;
			try {
				service.submitProgrammePostponement("R0020934", "KCLDC_Y4", document, null);
				fail("Expected Drive upload failure");
			} catch (IOException expected) {
				assertFalse(drive.files.containsKey("file-2"));
				assertTrue(drive.files.containsKey("file-1"));
			}
			assertEquals(Integer.valueOf(0), new JdbcTemplate(dataSource).queryForObject(
					"select count(*) from postponements where Student_ID=?", Integer.class, "R0020934"));
		} finally {
			ReflectionTestUtils.setField(target, "driveStorage", original);
		}
	}

	private static class FakeDrive extends GoogleDriveDocumentStorage {
		private final Map<String, byte[]> files = new HashMap<String, byte[]>();
		private int uploads;
		private int failOnUpload;

		FakeDrive() {
			super(new MockEnvironment());
		}

		@Override
		public boolean isEnabled() {
			return true;
		}

		@Override
		public String upload(int postponementId, byte[] document) throws IOException {
			uploads++;
			if (uploads == failOnUpload) {
				throw new IOException("Controlled upload failure");
			}
			String id = "file-" + uploads;
			files.put(id, document);
			return id;
		}

		@Override
		public InputStream open(String id) {
			return new ByteArrayInputStream(files.get(id));
		}

		@Override
		public void delete(String id) {
			files.remove(id);
		}
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void documentFailureRollsBackProgrammeAndRemovesOnlyNewFiles() throws IOException {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl", PostponementServiceImpl.class);
		final PostponementDAO realDao = applicationContext.getBean("postponementJpaRepository", PostponementDAO.class);
		final Path directory = temporaryFolder.newFolder().toPath();
		final ArrayList<Integer> generatedIds = new ArrayList<Integer>();
		PostponementDAO dao = (PostponementDAO) Proxy.newProxyInstance(PostponementDAO.class.getClassLoader(),
				new Class<?>[] { PostponementDAO.class }, new InvocationHandler() {
					public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
						try {
							Object result = method.invoke(realDao, args);
							if ("createProgrammePostponementGetId".equals(method.getName())) {
								@SuppressWarnings("unchecked")
								ArrayList<Integer> ids = (ArrayList<Integer>) result;
								generatedIds.addAll(ids);
								Files.write(directory.resolve(ids.get(1) + ".pdf"), "existing".getBytes(StandardCharsets.UTF_8));
							}
							return result;
						} catch (InvocationTargetException e) {
							throw e.getCause();
						}
					}
				});
		setServiceDao(service, dao);
		try {
			service.submitProgrammePostponement("R0020934", "KCLDC_Y4",
					"document".getBytes(StandardCharsets.UTF_8), directory);
			fail("Expected a file collision");
		} catch (IOException expected) {
			assertEquals(2, generatedIds.size());
		} finally {
			setServiceDao(service, realDao);
		}

		assertEquals(Integer.valueOf(0), new JdbcTemplate(dataSource).queryForObject(
				"select count(*) from postponements where Student_ID=?", Integer.class, "R0020934"));
		assertFalse(Files.exists(directory.resolve(generatedIds.get(0) + ".pdf")));
		assertEquals("existing", new String(Files.readAllBytes(directory.resolve(generatedIds.get(1) + ".pdf")),
				StandardCharsets.UTF_8));
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void invalidRegistrationDoesNotCreateSubmission() throws IOException {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl", PostponementServiceImpl.class);
		Path directory = temporaryFolder.newFolder().toPath();
		try {
			service.submitModulePostponement("R0004444", "COMP8016", 24248, new byte[] {1}, directory);
			fail("Expected mismatched module rejection");
		} catch (IllegalArgumentException expected) {
			assertEquals(Integer.valueOf(0), new JdbcTemplate(dataSource).queryForObject(
					"select count(*) from postponements where Student_ID=?", Integer.class, "R0004444"));
		}
		try {
			service.submitProgrammePostponement("R0004444", "KCLDC_Y4", new byte[] {1}, directory);
			fail("Expected missing registration rejection");
		} catch (IllegalArgumentException expected) {
			assertEquals(Integer.valueOf(0), new JdbcTemplate(dataSource).queryForObject(
					"select count(*) from postponements where Student_ID=?", Integer.class, "R0004444"));
		}
		assertEquals(0, directory.toFile().list().length);
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void assignedLecturerCanRejectAndOptionalReasonIsStored() {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl", PostponementServiceImpl.class);
		PostponementDAO dao = applicationContext.getBean("postponementJpaRepository", PostponementDAO.class);
		int id = dao.createPostponementGetId("R0020934", "L002", "KCLDC_Y4", "COMP8038");
		markModulePaid(id);
		try {
			service.decidePostponement(id, "L001", "Rejected", "reason");
			fail("Expected unauthorised decision rejection");
		} catch (InvalidPostponementStateException expected) {
			assertEquals("False", dao.getPostponement(id).getApproval());
		}
		setAuthentication("L002", "ROLE_LECTURER");
		service.decidePostponement(id, "L002", "Rejected", "  Further evidence needed  ");
		assertEquals("Rejected", dao.getPostponement(id).getApproval());
		assertEquals("L002", dao.getPostponement(id).getDecisionLecturerId());
		assertEquals("Further evidence needed", dao.getPostponement(id).getRejectionReason());

		int secondId = dao.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		markModulePaid(secondId);
		setAuthentication("L001", "ROLE_LECTURER");
		service.decidePostponement(secondId, "L001", "Rejected", "Incomplete form");
		assertEquals("Incomplete form", dao.getPostponement(secondId).getRejectionReason());
		assertTrue(dao.getPostponement(secondId).getApproval().equals("Rejected"));

		int thirdId = dao.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8038");
		try {
			service.decidePostponement(thirdId, "L001", "Rejected", "  ");
			fail("A rejection needs a reason");
		} catch (InvalidPostponementStateException expected) {
			assertEquals("False", dao.getPostponement(thirdId).getApproval());
		}
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void nonexistentPostponementDecisionMakesNoChange() {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl",
				PostponementServiceImpl.class);

		try {
			service.decidePostponement(999999, "L001", "True");
			fail("Expected missing postponement rejection");
		} catch (InvalidPostponementStateException expected) {
			assertTrue(expected.getMessage().contains("does not exist"));
		}
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void duplicatePendingSubmissionIsRejected() throws IOException {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl",
				PostponementServiceImpl.class);
		Path directory = temporaryFolder.newFolder().toPath();
		byte[] document = "test document".getBytes(StandardCharsets.UTF_8);

		service.submitModulePostponement("R0004444", "COMP8040", 24248, document, directory);
		try {
			service.submitModulePostponement("R0004444", "COMP8040", 24248, document, directory);
			fail("Expected duplicate pending submission rejection");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("pending module postponement"));
		}

		assertEquals(Integer.valueOf(1), new JdbcTemplate(dataSource).queryForObject(
				"select count(*) from postponements where Student_ID=? and Module_ID=?",
				Integer.class, "R0004444", "COMP8040"));
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void concurrentDuplicateSubmissionsDoNotBothCommit() throws Exception {
		PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl",
				PostponementServiceImpl.class);
		Path directory = temporaryFolder.newFolder().toPath();
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);
		Callable<Boolean> submit = () -> {
			ready.countDown();
			if (!start.await(15, TimeUnit.SECONDS)) {
				throw new IllegalStateException("Concurrent submission did not start");
			}
			try {
				service.submitModulePostponement("R0004444", "COMP8040", 24248,
						"test document".getBytes(StandardCharsets.UTF_8), directory);
				return true;
			} catch (IllegalArgumentException duplicate) {
				assertTrue(duplicate.getMessage().contains("pending module postponement"));
				return false;
			}
		};
		try {
			Future<Boolean> first = executor.submit(submit);
			Future<Boolean> second = executor.submit(submit);
			assertTrue(ready.await(15, TimeUnit.SECONDS));
			start.countDown();
			assertTrue(first.get(30, TimeUnit.SECONDS) != second.get(30, TimeUnit.SECONDS));
			assertEquals(Integer.valueOf(1), new JdbcTemplate(dataSource).queryForObject(
					"select count(*) from postponements where Student_ID=? and Module_ID=?",
					Integer.class, "R0004444", "COMP8040"));
		} finally {
			start.countDown();
			executor.shutdownNow();
			assertTrue(executor.awaitTermination(15, TimeUnit.SECONDS));
		}
	}

	@Test
	@DatabaseSetup(value = "classpath:databaseEntries.xml", type = DatabaseOperation.CLEAN_INSERT)
	public void concurrentDecisionsCannotBothSucceed() throws Exception {
		final PostponementServiceImpl service = applicationContext.getBean("postponementServiceImpl", PostponementServiceImpl.class);
		PostponementDAO dao = applicationContext.getBean("postponementJpaRepository", PostponementDAO.class);
		final int id = dao.createPostponementGetId("R0004444", "L001", "KCMSD_Y5", "COMP8040");
		markModulePaid(id);
		final CountDownLatch ready = new CountDownLatch(2);
		final CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);
		try {
			Future<Boolean> approval = executor.submit(decisionAttempt(service, id, "True", ready, start));
			Future<Boolean> rejection = executor.submit(decisionAttempt(service, id, "Rejected", ready, start));
			assertTrue(ready.await(15, TimeUnit.SECONDS));
			start.countDown();
			boolean approved = approval.get(15, TimeUnit.SECONDS);
			boolean rejected = rejection.get(15, TimeUnit.SECONDS);
			assertTrue(approved != rejected);
			assertEquals(approved ? "True" : "Rejected", dao.getPostponement(id).getApproval());
			assertEquals("L001", dao.getPostponement(id).getDecisionLecturerId());
		} finally {
			start.countDown();
			executor.shutdownNow();
			assertTrue(executor.awaitTermination(15, TimeUnit.SECONDS));
		}
	}

	private Callable<Boolean> decisionAttempt(final PostponementServiceImpl service, final int id,
			final String decision, final CountDownLatch ready, final CountDownLatch start) {
		return new Callable<Boolean>() {
			public Boolean call() throws Exception {
				ready.countDown();
				if (!start.await(15, TimeUnit.SECONDS)) {
					throw new IllegalStateException("Concurrent decision did not start");
				}
				setAuthentication("L001", "ROLE_LECTURER");
				try {
					service.decidePostponement(id, "L001", decision, "Rejected".equals(decision) ? "reason" : null);
					return true;
				} catch (InvalidPostponementStateException expected) {
					return false;
				} finally {
					SecurityContextHolder.clearContext();
				}
			}
		};
	}

	private void setAuthentication(String username, String role) {
		SecurityContextHolder.getContext().setAuthentication(
				new UsernamePasswordAuthenticationToken(username, "unused",
						AuthorityUtils.createAuthorityList(role)));
	}

	private PostponementDAO failingDao(final PostponementDAO delegate, final int failOnCall) {
		return (PostponementDAO) Proxy.newProxyInstance(
				PostponementDAO.class.getClassLoader(),
				new Class<?>[] { PostponementDAO.class },
				new InvocationHandler() {
					private int callCount;

					public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
						if ("createProgrammePostponement".equals(method.getName())) {
							callCount++;
							if (callCount == failOnCall) {
								method.invoke(delegate, args);
								throw new IllegalStateException("Injected module association failure");
							}
						}
						return method.invoke(delegate, args);
					}
				});
	}

	private PostponementDAO failingStatusUpdateDao(final PostponementDAO delegate) {
		return (PostponementDAO) Proxy.newProxyInstance(
				PostponementDAO.class.getClassLoader(),
				new Class<?>[] { PostponementDAO.class },
				new InvocationHandler() {
					public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
						if ("updatePostponementStatusIfPending".equals(method.getName())) {
							method.invoke(delegate, args);
							throw new IllegalStateException("Injected status update failure");
						}
						return method.invoke(delegate, args);
					}
				});
	}

	private void setServiceDao(PostponementServiceImpl service, PostponementDAO dao) {
		try {
			Object target = ((Advised) service).getTargetSource().getTarget();
			ReflectionTestUtils.setField(target, "postponementDAO", dao);
		} catch (Exception e) {
			throw new IllegalStateException("Could not replace the transactional service DAO", e);
		}
	}
}
