package com.postponementsystem.mvc;

import org.junit.ClassRule;
import org.junit.runner.RunWith;
import org.junit.runners.Suite;

@RunWith(SeleniumUiTestSuite.ProgressSuite.class)
@Suite.SuiteClasses({
		AdminWorkflowUiTest.class,
		AsyncApiUiTest.class,
		NotificationUiTest.class,
		PostponementTest.class,
		LecturerTest.class,
		LoginTest.class,
		ModuleTest.class,
		NavActiveUnderlineUiTest.class,
		ProgrammeTest.class,
		RoleWorkflowUiTest.class,
		SubmissionPaymentUiTest.class,
		StudentRegistrationUiTest.class,
		StudentSeleniumTest.class
})
public class SeleniumUiTestSuite {
	public static class ProgressSuite extends Suite {
		public ProgressSuite(Class<?> klass, org.junit.runners.model.RunnerBuilder builder)
				throws org.junit.runners.model.InitializationError {
			super(klass, builder);
			String only = System.getProperty("postponement.ui.only", "").trim();
			if (!only.isEmpty()) {
				java.util.List<String> names = java.util.Arrays.asList(only.split("\\s*,\\s*"));
				try {
					filter(new org.junit.runner.manipulation.Filter() {
						@Override
						public boolean shouldRun(org.junit.runner.Description d) {
							return d.isSuite() || names.contains(simple(d.getClassName()));
						}

						@Override
						public String describe() {
							return "postponement.ui.only=" + only;
						}
					});
				} catch (org.junit.runner.manipulation.NoTestsRemainException e) {
					throw new org.junit.runners.model.InitializationError(e);
				}
			}
		}

		private static String simple(String className) {
			return className.substring(className.lastIndexOf('.') + 1);
		}

		@Override
		public void run(org.junit.runner.notification.RunNotifier notifier) {
			notifier.addListener(new UiProgressListener());
			super.run(notifier);
		}
	}

	@ClassRule
	public static final AutonomousUiTestEnvironment environment = new AutonomousUiTestEnvironment();
}
