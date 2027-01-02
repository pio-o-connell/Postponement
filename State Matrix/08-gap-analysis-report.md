# 08 — State matrix and business-rule gap analysis

## Executive summary

The current application has a concrete pending/approved/rejected/withdrawn application lifecycle, with archive as a separate overlay; programme status is derived from child decisions. Normal lecturer decisions are restricted to paid, pending, unarchived applications and use a conditional update. A browser return can confirm payment without webhooks by retrieving and validating the Stripe Checkout session. These are implementation observations, not proof of deployed behavior.

The highest-priority confirmed gaps are incomplete refund status reconciliation, refund actor attribution, and differences between normal decisions and administrative corrections. Other significant risks concern recovery when a browser does not return, concurrent enrolment, and the last-administrator invariant. Institutional decisions are needed for administrative overrides, late payments and programme-approval consequences.

**Baseline:** branch `master`, commit `4ec757e8f954e21a55bca5577d93570280ea5272`. **Scope:** local repository, including controllers, services, repositories, mappings, Spring configuration, JSP/JS, setup/reset/migration SQL and test sources. **Method:** static inspection; tests were not run and no database or application files were changed for this audit. Findings are not a penetration test or a guarantee about data already deployed.

**Counts:** 22 JPA entity classes; 49 identified named state values across 16 dimensions (including derived, dormant and archive-overlay values; see [01](01-state-inventory.md)); 34 transition/action cases examined ([02](02-state-transition-matrix.md)); 15 distinct findings below. Cases and state values are not all possible state combinations.

| Classification | Count | Severity | Count |
|---|---:|---|---:|
| PASS | 0 | CRITICAL | 0 |
| PARTIAL | 10 | HIGH | 7 |
| FAIL | 1 | MEDIUM | 8 |
| MISSING | 0 | LOW | 0 |
| UNVERIFIED | 1 | | |
| CLARIFICATION | 3 | | |

Counts describe the **15 gap findings**, not all positive observations in the matrices. No CRITICAL finding is asserted; absence of one is not proof of security or financial correctness. Severity reflects potential impact, not an observed production incident.

## Defect resolution register

The original findings below remain an immutable description of the audit at its stated baseline, not a claim that later code is unchanged. This register tracks implementation separately from the audit classification and from the three-pass execution statuses. HSQLDB and static SQL checks do not establish MySQL, PostgreSQL, Stripe or deployed behavior. Changes listed as in progress have not completed all requested verification.

| ID | Original finding and source | Classification / severity | Required action | Implementation status | Test evidence and verification |
|---|---|---|---|---|---|
| G01 | [Refund terminal reconciliation](#g01--refunds-lack-an-active-terminal-status-reconciliation-path) | PARTIAL / HIGH | Provide safe authorized non-webhook reconciliation, including uncertain requests. | In progress | An administrator can retrieve and validate a Stripe refund and record its status, including a previously unknown ID. HSQLDB/stub tests cover recovery and access control; real Stripe and database verification remain outstanding. A reservation without an identifiable Stripe refund remains pending. |
| G02 | [Payment return recovery](#g02--payment-confirmation-depends-on-return-or-later-retry) | PARTIAL / HIGH | Verify session checks and define safe recovery for lost returns. | In progress | An enabled administrator can check a recorded attempt using server-side Stripe verification without creating another Checkout. HSQLDB/stub tests cover access, mismatches and repeated checks. Recovery is not automatic; missing session IDs, lecturer notifications and real Stripe behavior remain outstanding. |
| G03 | [Admin correction payment gate](#g03--administrative-correction-bypasses-the-normal-paid-decision-gate) | PARTIAL / HIGH | Preserve ordinary gate; obtain policy for administrative overrides. | Deferred | Policy-dependent; not verified. |
| G04 | [Creation rules differ](#g04--student-and-administrative-creation-apply-different-limits-and-document-rules) | CLARIFICATION / MEDIUM | Compare paths and establish approved admin exceptions. | Deferred | Policy decision required. |
| G05 | [Active enrolment uniqueness](#g05--active-enrolment-uniqueness-lacks-a-complete-db-invariant) | PARTIAL / HIGH | Enforce and test the invariant under concurrent requests and direct writes. | In progress | A unique active-enrolment safeguard was added to setup/reset scripts and separate migrations. HSQLDB tests cover concurrent direct inserts and historical rows. MySQL/PostgreSQL migration and concurrency behavior remain unverified. |
| G06 | [Archived offering eligibility](#g06--archived-offering-eligibility-differs-by-path) | PARTIAL / MEDIUM | Align eligible paths and document any approved exception. | In progress | Application creation and registration reject archived programmes or offerings; targeted HSQLDB tests passed. Database-specific verification and any institutional exception remain open. |
| G07 | [Registration year validation](#g07--direct-module-registration-does-not-compare-the-enrolment-year) | PARTIAL / MEDIUM | Reject cross-year direct registration. | In progress | `AcademicStructureServiceTest` passed on HSQLDB; MySQL/PostgreSQL and end-to-end verification outstanding. |
| G08 | [Refund administrator attribution](#g08--refund-initiation-does-not-record-the-administrator) | FAIL / HIGH | Resolve enabled authenticated administrator from existing account and persist its ID in both entry paths. | In progress | `PaymentProcessingTest` passed on HSQLDB for service authorization and MVC/REST entry-point attribution with a stub gateway; provider and real-database verification remain outstanding. |
| G09 | [Correction timestamps and archived documents](#g09--correction-timestamps-and-archived-document-policy-are-inconsistent-or-unclear) | PARTIAL / MEDIUM | Confirm correction timestamp and archived-document policy; test restoration. | Deferred | Policy decision required. |
| G10 | [Notification recovery](#g10--lecturer-notification-has-no-identified-retry-or-crash-recovery) | PARTIAL / MEDIUM | Design recovery without unsafe duplicate delivery. | In progress | An enabled administrator can resolve a CLAIMED status after stopping the worker and checking delivery; no email or automatic retry is triggered. HSQLDB tests cover both outcomes, access and repeat claims. Live mail and operator verification remain outstanding. |
| G11 | [PostgreSQL trigger parity](#g11--postgresql-reset-and-fresh-setup-trigger-definitions-diverge) | PARTIAL / MEDIUM | Align reset and fresh guard definitions and verify database behavior. | In progress | `DatabaseSetupScriptsTest` passed static function and trigger parity checks; no PostgreSQL execution or installed-schema update. |
| G12 | [Payment identity comparison](#g12--payment-ownership-compares-java-strings-differently-from-db-identifiers) | PARTIAL / MEDIUM | Establish identity comparison consistent with database authentication. | In progress | Payment ownership and the student payment list now compare through the student record using its database collation; HSQLDB tests cover case variants and another student. MySQL/PostgreSQL collation and authentication behavior remain unverified. |
| G13 | [Last enabled administrator](#g13--last-enabled-administrator-check-is-not-proven-under-concurrent-changes) | UNVERIFIED / HIGH | Enforce and test atomic last-admin protection. | In progress | A singleton guard now serializes application account changes; an HSQLDB race and missing-guard test passed. The earlier administrator-row-only experiment failed and was removed. MySQL/PostgreSQL behavior, migration and writes outside the updated application remain unverified. |
| G14 | [Late-payment policy](#g14--financial-handling-of-a-payment-returned-after-withdrawal-is-unspecified) | CLARIFICATION / HIGH | Obtain a policy for before/after withdrawal or decision and ineligible applications. | Deferred | No automatic refund or reinstatement assumed. |
| G15 | [Registration consequences](#g15--programme-approvals-registration-consequences-are-documented-inconsistently) | CLARIFICATION / MEDIUM | Confirm approval consequences and preserve historical snapshots. | Deferred | README now describes current decision path; institutional policy remains unresolved. |

## Verification passes

The passes organise the existing findings without changing their IDs, evidence, classifications or severities. Each finding has one primary pass below; deployment verification can revisit findings from earlier passes. These are proposed checks, not tests performed.

| Pass | Scope | Primary findings |
|---|---|---|
| 1 — Core application, without Stripe | Accounts, authentication and permissions; programme/module registration; application submission, editing and withdrawal; lecturer/admin access and decisions; approval/rejection; archive/restore; duplicates, concurrency, notifications, MVC/REST consistency and persistence. | G03, G04, G05, G06, G07, G09, G13, G15 |
| 2 — Payment integration | Checkout, success/cancellation, return/session verification, payment persistence, retry and uncertain outcomes, refunds and payment-triggered notifications. | G01, G02, G08, G10, G12, G14 |
| 3 — Heroku/deployment | PostgreSQL compatibility, configuration, deployed schema and operational concurrency/recovery. Revisit payment and refund behavior in the target environment. | G11 |

### Pass 1 — payment gate remains in scope

Do not contact Stripe or remove/bypass the payment rule. In a disposable test environment, use controlled payment records or a gateway test double to check that an unpaid pending application cannot be approved or rejected through the ordinary decision path, while a paid, pending, unarchived application can be decided by an authorized lecturer or administrator. Test unauthorized actors, repeated decisions and archived applications separately. Check administrative correction independently: G03 records that its behavior differs and the intended override policy remains unresolved.

Use test doubles for external mail and document storage where needed, and exercise core notification behavior without a live provider. G10 specifically concerns *payment-triggered* lecturer mail and belongs primarily in Pass 2. Verify duplicate prevention, registration and concurrent decisions against a disposable local MySQL database as well as any applicable isolated tests; HSQL alone does not establish MySQL trigger or locking behavior.

### Pass 2 — payment provider integration

After the core pass, use a dedicated Stripe test environment to verify checkout initiation, successful and cancelled returns, session association and validation, persisted outcomes, retries and uncertain/late payments. Verify refund attribution, terminal-status reconciliation and notification recovery. Do not treat test doubles from Pass 1 as proof of provider behavior.

### Pass 3 — deployment verification

After local MySQL verification, check PostgreSQL setup/reset parity (G11), deployed configuration and schema, and database-specific concurrency and recovery, including G05 and G13. Revisit G01/G02/G10 and payment/refund operations using an approved deployment test procedure. Webhooks are currently deliberately disabled; deciding whether to activate them requires a separate design decision and authorization, not an assumption that they must be enabled. Production payment or refund checks require explicit authorization and must not be inferred from local results.

### Verification records

The following links map findings to separate execution items in the [central register](09-verification-execution-register.md). Every listed item is initially `NOT STARTED`; the register is the source of current execution status and links to run histories. This initial snapshot does not replace or alter any finding's classification, severity or evidence.

| Finding | Verification records | Initial execution status |
|---|---|---|
| G01 | [P2-005](09-verification-execution-register.md#pass-2), [P3-005, P3-006](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G02 | [P2-002, P2-003, P2-004](09-verification-execution-register.md#pass-2), [P3-005, P3-006](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G03 | [P1-006, P1-007, P1-009, P1-015](09-verification-execution-register.md#pass-1), [P3-003](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G04 | [P1-004, P1-005, P1-015](09-verification-execution-register.md#pass-1), [P3-003](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G05 | [P1-003, P1-013](09-verification-execution-register.md#pass-1), [P3-002, P3-004](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G06 | [P1-003](09-verification-execution-register.md#pass-1) | NOT STARTED |
| G07 | [P1-003](09-verification-execution-register.md#pass-1) | NOT STARTED |
| G08 | [P2-005](09-verification-execution-register.md#pass-2), [P3-005](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G09 | [P1-006, P1-009, P1-010, P1-015](09-verification-execution-register.md#pass-1), [P3-003](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G10 | [P2-006](09-verification-execution-register.md#pass-2), [P3-005](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G11 | [P3-001, P3-002](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G12 | [P2-002, P2-008](09-verification-execution-register.md#pass-2), [P3-005](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G13 | [P1-002, P1-013](09-verification-execution-register.md#pass-1), [P3-004](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G14 | [P2-007](09-verification-execution-register.md#pass-2), [P3-005](09-verification-execution-register.md#pass-3) | NOT STARTED |
| G15 | [P1-016](09-verification-execution-register.md#pass-1), [P3-003](09-verification-execution-register.md#pass-3) | NOT STARTED |

## Findings

### G01 — Refunds lack an active terminal-status reconciliation path

**PARTIAL / HIGH — confirmed code-path gap.** The [payment integration specification](../implementations/Application%20and%20Payment%20Integration%20Specification.md#L441) requires Stripe confirmation to update refund status, not treating submission as success. [PaymentServiceImpl.initiateRefund](../src/main/java/com/postponementsystem/service/PaymentServiceImpl.java#L164) reserves a refund and records the returned ID; [markRefundSubmitted](../src/main/java/com/postponementsystem/repository/PaymentJpaRepository.java#L334) moves it to PROCESSING. Final status handling is in [processRefundEvent](../src/main/java/com/postponementsystem/service/PaymentServiceImpl.java#L275), while [security](../src/main/webapp/WEB-INF/spring-security.xml#L18) denies webhooks and MVC excludes the controller. No active refund-status retrieval/reconciliation route was found. Consequently PROCESSING or an uncertain PENDING reservation can remain unresolved, blocking further refund reservations and understating totals. This does **not** mean webhooks are required; the later [design decision](../implementations/Stripe%20Checkout%20Without%20Webhooks.md#L401) explicitly defers them.

**Tests:** [refund webhook test](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L529) calls the processor directly; [timeout test](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L547) verifies the conservative stuck reservation. Neither establishes active reconciliation.

### G02 — Payment confirmation depends on return or later retry

**PARTIAL / HIGH — confirmed limitation; operational frequency unverified.** [PaymentController.success](../src/main/java/com/postponementsystem/controllers/PaymentController.java#L85) retrieves and verifies the returned session, and [createCheckoutSession](../src/main/java/com/postponementsystem/service/PaymentServiceImpl.java#L65) can recover an existing paid session on a later pay attempt if still payable. Ordinary cancel merely redirects. No always-running recovery or operator reconciliation action was identified; a browser closure, asynchronous completion or uncertain old attempt can leave local status PROCESSING. This is a consequence of the existing return/retrieval design, **not** a recommendation to require webhooks. The [later checkout specification](../implementations/Stripe%20Checkout%20Without%20Webhooks.md#L264) explicitly adopts this design.

**Tests:** [resume and mismatch tests](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L319) use stub sessions; no real Stripe/no-return recovery was established.

### G03 — Administrative correction bypasses the normal paid decision gate

**PARTIAL / HIGH — confirmed interface/rule difference; intended override requires clarification.** Normal [decidePostponement](../src/main/java/com/postponementsystem/service/PostponementServiceImpl.java#L160) requires paid, pending, unarchived and authorized status. Admin-only [correctPostponement](../src/main/java/com/postponementsystem/service/PostponementServiceImpl.java#L840) allows the four known decision values and calls [updateDecisionDetails](../src/main/java/com/postponementsystem/repository/PostponementJpaRepository.java#L751) without those checks. Thus an admin correction can set an unpaid or archived record to approved/rejected. The documented [payment rule](../implementations/Application%20and%20Payment%20Integration%20Specification.md#L274) expressly restricts lecturer review; whether a controlled admin override is allowed is not established.

**Tests:** [REST correction](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L302) uses a payment marked successful; no unpaid correction assertion was identified.

### G04 — Student and administrative creation apply different limits and document rules

**CLARIFICATION / MEDIUM — confirmed difference; policy undecided.** Student [submitModule/submitProgramme](../src/main/java/com/postponementsystem/service/PostponementServiceImpl.java#L250) require a document and enforce active limits of three module applications and one programme application. [createAdministrativePostponement](../src/main/java/com/postponementsystem/service/PostponementServiceImpl.java#L776) requires admin and reason but does not call those limit or document checks. [Payment-choice specification](../implementations/Integrate%20payment%20choice%20into%20Postponement%20application%20submission.md#L244) preserves existing submission limits but does not settle admin exceptions.

**Tests:** [REST administrative creation](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L320) checks request/registration; no test establishing the intended exception was identified.

### G05 — Active enrolment uniqueness lacks a complete DB invariant

**PARTIAL / HIGH — confirmed constraint gap; race outcome unverified.** [enrol](../src/main/java/com/postponementsystem/service/AcademicStructureService.java#L127) checks for an active student/programme enrolment but does not take the student lock used by [replaceStudentRegistrations](../src/main/java/com/postponementsystem/service/AcademicStructureService.java#L354). Both fresh schemas uniquely constrain student/programme/**start date**, not active student/programme: [PostgreSQL](../DatabaseSetup-postgresql.sql#L308), [MySQL](../DatabaseSetup-postponement_system_v2.sql#L428). Different start dates or direct writes can therefore produce more than one active enrolment; independent concurrent attempts require database-specific verification. Per-enrolment offering uniqueness then does not prevent the same offering under separate enrolments.

**Tests:** [registration management](../src/test/java/com/postponementsystem/repository/StudentRegistrationManagementTest.java#L66) checks normal replacement, not this cross-path concurrent case.

### G06 — Archived-offering eligibility differs by path

**PARTIAL / MEDIUM — confirmed differences; precise policy needs confirmation.** Admin replacement rejects an archived programme and selects active offerings in [replaceStudentRegistrations](../src/main/java/com/postponementsystem/service/AcademicStructureService.java#L354), consistent with the [registration specification](../implementations/Administrator%20%E2%80%93%20Manage%20Student%20Programme%20and%20Module%20Registrations.md#L181). Direct [enrol/register](../src/main/java/com/postponementsystem/service/AcademicStructureService.java#L127) and [module-application creation](../src/main/java/com/postponementsystem/repository/PostponementJpaRepository.java#L273) apply different archive predicates; specifically module creation's registration query does not filter `o.archivedAt`. A hidden form option is not a server-side check.

**Tests:** [archived selection](../src/test/java/com/postponementsystem/repository/StudentRegistrationManagementTest.java#L111) covers replacement, not all other paths.

### G07 — Direct module registration does not compare the enrolment year

**PARTIAL / MEDIUM — confirmed service-path difference; intended policy needs confirmation.** [register](../src/main/java/com/postponementsystem/service/AcademicStructureService.java#L142) checks that the offering belongs to the programme and is unarchived, but does not compare its programme-year ID to the active enrolment's year. [replaceStudentRegistrations](../src/main/java/com/postponementsystem/service/AcademicStructureService.java#L354) does restrict selected CRNs to the specified programme/year. The direct admin setup route is [AcademicController.register](../src/main/java/com/postponementsystem/controllers/AcademicController.java#L127).

**Tests:** [replacement invalid selection](../src/test/java/com/postponementsystem/repository/StudentRegistrationManagementTest.java#L91) does not establish direct-register cross-year behavior.

### G08 — Refund initiation does not record the administrator

**FAIL / HIGH — confirmed requirement gap.** The [specification](../implementations/Application%20and%20Payment%20Integration%20Specification.md#L606) requires recording the initiating administrator. Both [MVC refund](../src/main/java/com/postponementsystem/controllers/PaymentController.java#L199) and [REST refund](../src/main/java/com/postponementsystem/controllers/rest/PaymentRestController.java#L49) pass `0` as `initiatedBy`; [createRefund](../src/main/java/com/postponementsystem/repository/PaymentJpaRepository.java#L295) persists it. The authenticated identity is therefore not captured by these routes.

**Tests:** [refund tests](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L529) also use `0`; no positive initiator assertion was identified.

### G09 — Correction timestamps and archived-document policy are inconsistent or unclear

**PARTIAL / MEDIUM — confirmed metadata/path difference; archive-access policy needs clarification.** [withdrawIfPending](../src/main/java/com/postponementsystem/repository/PostponementJpaRepository.java#L726) sets `Withdrawn_At`, whereas [updateDecisionDetails](../src/main/java/com/postponementsystem/repository/PostponementJpaRepository.java#L751) changes decision/decision timestamp but does not clear or set `Withdrawn_At`. Admin correction can therefore leave a stale withdrawal timestamp or create a withdrawn status without one. Also [getPostponementForViewer](../src/main/java/com/postponementsystem/service/PostponementServiceImpl.java#L568) hides archived applications from non-admins, while [document download](../src/main/java/com/postponementsystem/controllers/PostponementController.java#L520) performs a separate ownership/lecturer check without that archived condition. Whether document access should follow the same policy needs a business decision.

**Tests:** [REST lifecycle](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L278) checks state/history, not these timestamp/access combinations.

### G10 — Lecturer notification has no identified retry or crash recovery

**PARTIAL / MEDIUM — confirmed limitation.** [claimLecturerNotification](../src/main/java/com/postponementsystem/repository/PaymentJpaRepository.java#L158) independently changes PENDING to CLAIMED; [PaymentController.notifyLecturersAfterPayment](../src/main/java/com/postponementsystem/controllers/PaymentController.java#L123) sends mail and records SENT or FAILED. Only PENDING is claimed, so failed delivery is not retried on refresh, and interruption after claim can leave CLAIMED. Payment remains succeeded, appropriately separate from mail delivery.

**Tests:** [failed notification test](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L204) explicitly checks no automatic retry; process-crash recovery not established.

### G11 — PostgreSQL reset and fresh-setup trigger definitions diverge

**PARTIAL / MEDIUM — confirmed source divergence; deployment impact unverified.** [PostgreSQL fresh setup](../DatabaseSetup-postgresql.sql#L105) and [guard installation script](../add-postponement-duplicate-guard-postgresql.sql#L74) fire on `UPDATE OF` named columns, including same-value assignments. [PostgreSQL reset](../seed-data/Postponement-PostgreSQL-MTU-Reset.sql#L79) compares old/new values and listens on all updates, following the [MySQL reset](../seed-data/Postponement-MySQL-MTU-Reset.sql#L114) approach. The definitions may perform different locking/check work for the same statement. Existing installations are not updated by editing setup files. Restoration of conflicting pending rows also requires runtime verification.

**Tests:** [DatabaseSetupScriptsTest](../src/test/java/com/postponementsystem/context/DatabaseSetupScriptsTest.java#L84) compares fresh setup with migration but does not establish reset/fresh parity. Real DB state and MySQL 5.7 CHECK behavior were not tested.

### G12 — Payment ownership compares Java strings differently from DB identifiers

**PARTIAL / MEDIUM — confirmed comparison difference; user impact unverified.** Database identifiers have case-insensitive collations in [MySQL setup](../DatabaseSetup-postponement_system_v2.sql#L10) and [PostgreSQL setup](../DatabaseSetup-postgresql.sql#L9), while [PaymentController](../src/main/java/com/postponementsystem/controllers/PaymentController.java#L71) and [PaymentServiceImpl](../src/main/java/com/postponementsystem/service/PaymentServiceImpl.java#L50) use case-sensitive Java `equals` against the principal. If authenticated spelling and stored student ID differ only in case, payment access may be refused even where database lookup matches. This is a potential availability issue, not evidence of unauthorized access.

**Tests:** [case-insensitive PostgreSQL account lookup](../src/test/java/com/postponementsystem/context/PostgresqlCompatibilityTest.java#L68) is not a payment ownership case; no such focused assertion was identified.

### G13 — Last-enabled-administrator check is not proven under concurrent changes

**UNVERIFIED / HIGH — potential race, not a confirmed incident.** [UserAccountServiceImpl.updateUser/deleteUser](../src/main/java/com/postponementsystem/service/UserAccountServiceImpl.java#L118) count enabled admins before mutating, with self-protection. No shared lock or database invariant is visible in those methods. Two different administrators concurrently changing each other's accounts may both observe more than one enabled administrator; exact database and transaction behavior needs a realistic test.

**Tests:** no concurrent last-administrator test was identified. Static inspection is insufficient to claim this race actually succeeds.

### G14 — Financial handling of a payment returned after withdrawal is unspecified

**CLARIFICATION / HIGH — confirmed possible path; expected policy unknown.** [confirmCheckoutReturn](../src/main/java/com/postponementsystem/service/PaymentServiceImpl.java#L116) validates ownership and Stripe session but does not require the application still be payable. [latePaymentsDoNotReopenWithdrawnOrDecidedApplications](../src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java#L93) checks that late payment does not reopen a decision/withdrawal. The [refund specification](../implementations/Application%20and%20Payment%20Integration%20Specification.md#L475) explicitly says not to automatically refund merely because of rejection or withdrawal. The correct late-payment notice, reconciliation and refund policy require institutional confirmation.

### G15 — Programme approval's registration consequences are documented inconsistently

**CLARIFICATION / MEDIUM — confirmed documentation conflict; business rule unknown.** [README decision section](../README.md#L898) says an individual decision does not remove programme registrations, whereas [README cutover section](../README.md#L1334) says approving a programme postponement deletes them. [decidePostponement](../src/main/java/com/postponementsystem/service/PostponementServiceImpl.java#L160) calls the conditional individual update; the registration deletion lives in [approveProgrammePostponement](../src/main/java/com/postponementsystem/repository/PostponementJpaRepository.java#L152), for which no active main-code caller was found. The intended policy must be decided rather than inferred from either statement.

**Tests:** [registration snapshot test](../src/test/java/com/postponementsystem/repository/StudentRegistrationManagementTest.java#L132) tests replacement preservation, not final programme-approval policy.

## Unverified requirements and dependencies

* Confirm whether administrative creation and correction may override student limits, document requirements, payment eligibility and terminal states (G03/G04).
* Confirm treatment of late payment, any approved refund policy and how a student is informed (G01/G02/G14).
* Confirm archived-record access, cross-year registration and whether final programme approval changes enrolments/registrations (G06/G07/G09/G15).
* Verify live schema versions, trigger installation, database isolation, MySQL version and production configuration; source setup scripts do not prove installed state (G05/G11/G13).
* G01 depends on a chosen non-webhook reconciliation design and the financial policy in G14. G03/G09 depend on explicit administrative override and audit semantics. G05/G06/G07 depend on a settled enrolment and registration model. G11 depends on which setup/migration path is supported. G13 depends on database concurrency behavior.

## Recommended priorities — do not implement as part of this audit

1. **Pass 1:** clarify administrative correction and archival rules; verify the payment gate without Stripe, registration invariants, role access and concurrent operations (G03–G07/G09/G13/G15).
2. **Pass 2:** agree refund/late-payment policy; verify reconciliation, notification recovery, identity comparisons and refund actor attribution (G01/G02/G08/G10/G12/G14).
3. **Pass 3:** verify PostgreSQL trigger/setup parity and deployed configuration, then revisit concurrency and payment recovery in the approved environment (G05/G11/G13 and Pass 2 findings).

See the proposed safe, disposable test cases in [07](07-test-coverage-analysis.md). These are recommendations only.

Read [01](01-state-inventory.md), [02](02-state-transition-matrix.md), [03](03-permission-matrix.md), [04](04-business-rule-matrix.md), [05](05-exceptional-scenarios.md), [06](06-concurrency-analysis.md) and [07](07-test-coverage-analysis.md) alongside this report.

## Specification crosswalk

The supplied [15-section specification](../implementations/State-matrix-15-section-specification.md) is addressed as follows: objectives/restrictions and repository investigation (sections 1–3) in [01](01-state-inventory.md) and this report; inventory (4) in 01; transitions (5) in 02; permissions (6) in 03; business rules (7) in 04; exceptions (8) in 05; concurrency (9) in 06; interface consistency (10) in 03 and 05; tests (11) in 07; classifications (12) in this report and 04; deliverables/report/completion (13–15) across all eight documents. This mapping does not imply every runtime scenario or business requirement was verifiable from static source.
