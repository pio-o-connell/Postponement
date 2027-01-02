# 07 — Test coverage analysis

## Evidence limits

The repository contains 50 Java test source files. Tests were **read, not run**: the audit specification prohibits changes to database schemas and records. No coverage percentage, passing status, production database version, Stripe account behavior or current deployment configuration is asserted. Tests named below provide evidence of intended assertions, not proof of their current result.

[test-repository-context.xml](../src/test/resources/test-repository-context.xml#L15) constructs an embedded HSQL database from `test-schema.sql`. MockMvc integration tests can exercise Spring Security, MVC, services and JPA against HSQL; that is not MySQL/PostgreSQL trigger coverage. Selenium tests require a browser/environment, and Stripe is stubbed in the cited payment cases.

## Identified tests versus execution

The table below identifies source coverage only. No verification execution is recorded by this documentation task. Current item statuses and any later run evidence are maintained separately in the [execution register](09-verification-execution-register.md); an automated test result does not automatically establish browser, MySQL or deployed success.

| Pass | Identified evidence | Execution record |
|---|---|---|
| 1 - local MySQL without live Stripe | Submission, REST/security, registration, HSQL concurrency and opt-in MySQL sources below; controlled payment records or doubles for the gate. | [Pass 1 items](09-verification-execution-register.md#pass-1); initially NOT STARTED. |
| 2 - local MySQL with Stripe test mode | Checkout, validation, refund and notification sources below mostly use HSQL and a stub gateway. | [Pass 2 items](09-verification-execution-register.md#pass-2); initially NOT STARTED. |
| 3 - Heroku/PostgreSQL | PostgreSQL compatibility/concurrency and setup sources; deployed execution not established. | [Pass 3 items](09-verification-execution-register.md#pass-3); initially NOT STARTED. |

The initial statuses above are a snapshot; consult the register for current status and its linked, append-only histories.

## Subsequent targeted tests

On 2027-01-02, at baseline commit `c4ec331126b30b7f38e2d413ae9bf4da18c0311e` with uncommitted remediation changes, `mvn "-Dtest=PaymentProcessingTest,AcademicStructureServiceTest,DatabaseSetupScriptsTest" test` completed with 36 tests, zero failures, zero errors and zero skipped. The payment and registration tests used HSQLDB and test doubles; the PostgreSQL guard comparison inspected SQL text. This is not a Pass 1 MySQL, Pass 2 Stripe or Pass 3 deployed result. The first attempted targeted run failed due to test compilation errors; the next run found two failures, which were corrected before this successful rerun.

A later combined run of `PaymentProcessingTest,RestApiTest,AcademicStructureServiceTest,DatabaseSetupScriptsTest` completed with 53 tests, zero failures, zero errors and zero skipped. An earlier combined run failed because separate Spring contexts tried to initialize the same in-memory database; the HSQLDB test context now generates a distinct database name per context. The combined run includes MVC and REST refund entry-point checks with a stub gateway, not a real Stripe refund.

A subsequent exploratory G13 HSQLDB race test failed: both concurrent administrator changes succeeded with an experimental row-lock implementation. That implementation was removed. This failure does not establish how MySQL or PostgreSQL behave.

After that experiment, a singleton guard was added. A focused HSQLDB race, a missing-guard fail-closed test, and SQL text checks passed: 8 tests, zero failures, errors or skips. This does not prove MySQL or PostgreSQL locking behavior, or protect against older application versions or direct database writes.

After adding the active-enrolment unique safeguard, two focused HSQLDB tests passed, including concurrent direct inserts with different start dates and multiple historical enrolments. The MySQL generated-column and PostgreSQL partial-index definitions and migrations have not been executed against those databases.

The broader isolated suite was rerun after these changes: 231 tests, zero failures, zero errors and four skipped. External-database URL environment variables were cleared; the configured-database diagnostic and browser workflow classes were excluded. The skipped tests are the opt-in MySQL concurrency, PostgreSQL compatibility, PostgreSQL concurrency and PostgreSQL HTTP load tests.

After adding manual Checkout recovery, `PaymentProcessingTest,RestApiTest,JspCompilationTest` passed 52 tests with zero failures, errors or skips. These tests use HSQLDB and a stub gateway, not Stripe or a deployed database.

The broader isolated suite was subsequently rerun with the same exclusions: 235 tests, zero failures, zero errors and four skipped.

After the archived-programme changes, `PostponementJpaRepositoryTest,AcademicStructureServiceTest,StudentRegistrationManagementTest` passed 37 HSQLDB tests. After adding payment identity checks and manual notification-claim resolution, `PaymentProcessingTest,PaymentControllerTest,RestApiTest,JspCompilationTest` passed 62 tests. Both runs had zero failures, errors or skips; neither verifies real databases, Stripe or mail delivery.

Before the later archived-offering change, the broader isolated Maven run on 2027-01-02 completed with 224 tests, zero failures, zero errors and four skipped. The skips were the opt-in MySQL concurrency, PostgreSQL compatibility, PostgreSQL concurrency and PostgreSQL HTTP load tests. The configured-application-database context diagnostic and browser workflow classes were excluded; the headless browser smoke test did run. External-database URL environment variables were cleared for the run. This result is not MySQL, PostgreSQL, Stripe or deployed verification.

After the archived-offering change, `PostponementJpaRepositoryTest,PostponementTransactionTest,AcademicStructureServiceTest` passed 41 tests with zero failures, errors or skips on HSQLDB. The new repository test checks that an archived offering cannot be used for module application creation; it does not resolve every archived-programme eligibility question.

The broader isolated suite was then rerun: 225 tests, zero failures, zero errors and four skipped. The same optional external-database tests were skipped and the same configured-database diagnostic and browser workflow classes were excluded.

After adding manual refund status reconciliation, `PaymentProcessingTest,RestApiTest,StripeWebhookControllerTest,JspCompilationTest` passed 47 tests, zero failures, errors or skips. This uses HSQLDB and a stub Stripe gateway; it covers matching and mismatched provider records, an uncertain reservation, repeat checks, terminal-status conflicts, administrator authorization and CSRF. It does not establish real Stripe, MySQL or PostgreSQL behavior.

| Workflow / matrix IDs | Inspected tests and actual assertions | Level / limits |
|---|---|---|
| T01/T02 submission | [PostponementTransactionTest](../src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java#L133) checks commit/rollback, programme submission and document cleanup. | HSQL Spring/JPA; live Drive not proven. |
| T04–T07 decisions/withdrawals | [RestApiTest](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L223) checks assigned lecturer, rejection reason, repeated decision, ownership and withdrawal. | MockMvc + security + HSQL; test marks payment successful via repository helper. |
| T08–T11 corrections/archive | [RestApiTest](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L278) checks admin correction, reassignment, archive, restore and history. | HSQL; unpaid override, timestamp consistency, archived document access and restore-conflict coverage not established (G03/G09/G11). |
| Duplicate submissions / decisions | [PostponementTransactionTest](../src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java#L434) checks one accepted duplicate and one winning concurrent decision. | HSQL threads; [MySQLConcurrencyTest](../src/test/java/com/postponementsystem/context/MySQLConcurrencyTest.java#L23) is opt-in for real MySQL; [PostgresqlConcurrencyTest](../src/test/java/com/postponementsystem/context/PostgresqlConcurrencyTest.java#L49) is opt-in and references retired legacy tables. Neither run. |
| T13–T20 Checkout | [PaymentProcessingTest](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L157) checks create/refresh/cancel; [mismatches](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L319) check owner, session, amount, currency, metadata, missing intent and unpaid. | HSQL + stubbed gateway; not an actual Stripe Checkout. Browser close + later reconciliation and live asynchronous outcomes remain unverified (G02/G14). |
| Payment concurrency | [simultaneousBrowserAndWebhookConfirmOnlyOnce](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L433) uses threads and calls event service directly; [simultaneousReservationsUseOneAttempt](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L581) checks same attempt. | HSQL; direct webhook service call does not prove active HTTP webhook (which is disabled). |
| T21–T24 refunds | [refund tests](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java) cover timeout, attribution and manual reconciliation using a stub; webhook tests invoke the inactive processor directly. | Real Stripe and database-specific behavior remain unverified (G01/G08). |
| T25–T27 notifications | [notification tests](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java) check failed delivery, an atomic claim and manual resolution without another claim. | Stubbed email and simulated interruption; actual delivery and operator verification are not established (G10). |
| T28–T32 registration | [StudentRegistrationManagementTest](../src/test/java/com/postponementsystem/repository/StudentRegistrationManagementTest.java#L66) checks selection, duplicate values, archived offerings, rollback and historical snapshot. | HSQL; independent direct enrol/register and concurrent cross-path races require more evidence (G05–G07). |
| Role access and CSRF | [RestApiTest](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L124) checks 401, roles, CSRF, own record and assigned lecturer. [PostponementDecisionSecurityTest](../src/test/java/com/postponementsystem/controllers/PostponementDecisionSecurityTest.java#L173) checks decision CSRF and role rules. | Does not establish every role × record × operation combination or deployed security. |
| UI | [SubmissionPaymentUiTest](../src/test/java/com/postponementsystem/mvc/SubmissionPaymentUiTest.java#L68) asserts unpaid obligation and UI; [StudentRegistrationUiTest](../src/test/java/com/postponementsystem/mvc/StudentRegistrationUiTest.java#L81) contains legacy `registration` table references. | Browser tests exist but were not run; compatibility with normalized schema is UNVERIFIED. |
| Setup parity | [DatabaseSetupScriptsTest](../src/test/java/com/postponementsystem/context/DatabaseSetupScriptsTest.java#L84) compares PostgreSQL fresh setup and migration function and checks MySQL guard text. | Static string checks; it does not compare the changed PostgreSQL reset function to fresh setup (G11). |

## Priority gaps in evidence by verification pass

The [verification passes](08-gap-analysis-report.md#verification-passes) retain all existing findings and separate core checks from provider integration.

1. **Core, without Stripe:** use controlled payment data or a test double to verify the unpaid decision gate and authorized paid decisions. Cover unpaid/archived/withdrawn admin corrections, stale timestamps, document access, cross-role ownership, retained sessions, last-admin concurrent mutations, duplicate submissions and registration changes (G03/G05/G09/G13). Check MySQL triggers, restore conflicts and concurrency in a disposable current-schema database.
2. **Payment integration:** use Stripe test mode for no-return/late return, failed asynchronous payment, timeout and idempotent recovery; check refund reconciliation, the acting administrator, full/partial repeat flows, notification recovery and account case variation (G01/G02/G08/G10/G12/G14).
3. **Deployment:** verify PostgreSQL current-schema triggers, same-value updates, restore conflicts and concurrent operations; compare setup/reset definitions and check the deployed schema and configuration (G05/G11/G13). Revisit payment and refund recovery in the approved environment.

Additional tests require separate authorization and a safe disposable environment; no recommendation here was implemented.
