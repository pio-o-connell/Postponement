# 09 - Verification execution register

## Purpose and operating rules

This register is the current index for stopping, resuming and repeating verification. The original audit classifications, severities and evidence remain in [08](08-gap-analysis-report.md); execution statuses below are a separate assessment. The audit was static and these are planned checks, not results.

**Register baseline:** `c4ec331126b30b7f38e2d413ae9bf4da18c0311e` (`master`, before this documentation update). The original audit baseline is recorded in [08](08-gap-analysis-report.md). A run must record the actual tested commit, not assume either baseline is still current.

The only execution statuses are `NOT STARTED`, `IN PROGRESS`, `PASS`, `FAIL`, `BLOCKED`, `DEFERRED`, and `NOT APPLICABLE`. Use `BLOCKED` with a reason when an environment, authorization, policy or prerequisite is missing; use `DEFERRED` for an explicit decision to postpone. Record why and who made any applicability or deferral decision. A policy question is not a test failure by itself.

**Initial fields inherited by every item below:** Actual result: not yet observed; Evidence: none; Run ID: none; Date: not run; Commit: not run; Notes: none. These describe the initial state, not an execution result. Each row supplies the verification ID, related finding, description, test reference, preconditions, procedure, expected result and current status; its pass and planned environment are inherited from its section. A dash in the finding column means no specific G finding was identified, not that no risk exists. References are candidate test sources or source evidence; they do not prove that the exact procedure is implemented or was executed.

1. Select the first `NOT STARTED` item in the next recommended pass; confirm the prerequisites and authorization. Use a disposable database and synthetic data for destructive or concurrent local checks; never run reset scripts against an existing shared database. Do not start provider or deployed checks without the relevant authorization.
2. When actual verification begins, including an attempted prerequisite check, create a uniquely named history file in [verification-history](verification-history/), using `RUN-YYYYMMDD-PASS-NNN.md`: substitute `PASS1`, `PASS2` or `PASS3` for `PASS` and a zero-padded sequence unique for that date and pass, for example `RUN-20261231-PASS1-001.md`. The example is a naming illustration, not an existing run. Never overwrite an existing file or reuse its run ID.
3. Use the record template below for the run and each item attempted. Enter the actual date, exact commit and environment (including database version, test level and configuration, without credentials), test references, procedure, expected result and actual observation. Add sanitized evidence links and issues. If a check cannot start, record its blocker and next action; do not fabricate observations.
4. Append dated progress entries as work proceeds. If interrupted, resume the same run by appending an entry; never replace earlier observations. A rerun or independent repeat uses a new run ID and file. Store each item's result in that run, even when a run covers multiple items. Keep run records and referenced evidence accessible; never put secrets, personal data or raw sensitive logs in the repository.
5. After recording each result, update only the relevant item's **current status** below, the pass summary, blocked/deferred list, history index and next action. Link the current status to the corresponding run record. Historical results remain in their original records, not copied into the register. If interrupted between writes, reconcile the index from the history before continuing. Record any correction as an appended entry explaining it, not by erasing the original.

A `PASS` applies only to the recorded environment, commit, test level and scope. HSQL or an automated test is not a MySQL, browser end-to-end or Heroku pass; local MySQL is not a deployed PostgreSQL pass. A partially covered item cannot be marked `PASS` until its complete documented procedure and expected result are verified or its scope is explicitly split into separately tracked items. Deployed verification requires actual authorized testing in the deployed environment.

## Three-pass overview and status summary

| Pass | Planned environment | NOT STARTED | IN PROGRESS | PASS | FAIL | BLOCKED | DEFERRED | NOT APPLICABLE |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| 1 | Disposable local MySQL; no live Stripe | 16 | 0 | 0 | 0 | 0 | 0 | 0 |
| 2 | Disposable local MySQL and dedicated Stripe test environment | 8 | 0 | 0 | 0 | 0 | 0 | 0 |
| 3 | Authorized Heroku deployment and its PostgreSQL database | 6 | 0 | 0 | 0 | 0 | 0 | 0 |

These are counts of the current item statuses, not historical run counts. Pass 2 uses Checkout redirect and return/session retrieval, not a local webhook requirement. Pass 3 webhook behavior is conditional on an explicit design and authorization; do not enable webhooks as part of verification.

Separate preliminary HSQLDB and static SQL results are documented in [07](07-test-coverage-analysis.md#subsequent-targeted-tests). They do not change the status of any MySQL, Stripe or deployed verification item.

## Verification item index

All rows begin `NOT STARTED`. The procedure and expected result are the planned scope; a test-source reference may cover only part of it. If the required policy is undecided, observe behavior safely but mark the policy-dependent assessment `BLOCKED` rather than guessing the intended rule.

### Pass 1

**Environment:** disposable local MySQL and locally running application; synthetic accounts/data, external mail/document storage stubbed or safely isolated, no live Stripe. Establish the exact application/test configuration and supported browser or API client in the run record. For paid scenarios use controlled payment records or a gateway double, not a real Stripe transaction.

| ID | Finding | Description | Test reference | Preconditions | Procedure | Expected result | Status |
|---|---|---|---|---|---|---|---|
| P1-001 | - | Authentication and role boundaries | [security and REST tests](07-test-coverage-analysis.md) | Synthetic student, lecturer and admin accounts; unauthenticated client | Sign in/out; access protected MVC and REST routes unauthenticated and as each role; check CSRF on mutations. | Only authenticated, authorized roles can access protected actions; missing CSRF is rejected. | NOT STARTED |
| P1-002 | G13 | User administration | [account service](../src/main/java/com/postponementsystem/service/UserAccountServiceImpl.java#L118) | Admin and non-admin accounts, including an isolated last enabled admin | Exercise create, enable/disable, delete and self/last-admin protections as permitted by the UI and API. | Unauthorized management and removal of the last enabled admin are rejected; permitted changes persist. | NOT STARTED |
| P1-003 | G05, G06, G07 | Programme and module registration | [registration tests](../src/test/java/com/postponementsystem/repository/StudentRegistrationManagementTest.java#L66) | Student, programme/year, active and archived offerings | Enrol, register and replace registrations; try duplicate, archived and cross-year selections through available paths. | Valid selections persist; invalid selections follow confirmed policy consistently; no more than one active enrolment for a student/programme. | NOT STARTED |
| P1-004 | G04 | Student application submission | [submission tests](../src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java#L133) | Registered student, assigned lecturer and synthetic PDF | Submit module and programme applications; try invalid registration, reason and document. | Valid submissions create the intended pending records; invalid input is rejected without partial records. | NOT STARTED |
| P1-005 | G04 | Limits and administrative creation | [admin REST test](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L320) | Student at applicable active limits; admin account; policy decision for admin exceptions | Attempt student submissions beyond each limit and compare administrative creation with and without documents. | Student limits hold; administrative exceptions match the approved policy, or the policy-dependent result is blocked. | NOT STARTED |
| P1-006 | G03, G09 | Student editing and withdrawal | [withdrawal test](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L278) | Owned pending and decided applications, including a programme group | Inspect available edit operations; withdraw owned pending records and attempt non-owner or already-decided withdrawal. | Only allowed withdrawal paths succeed; disallowed operations leave state unchanged; assess editing against approved policy. | NOT STARTED |
| P1-007 | G03 | Payment gate without Stripe | [review eligibility](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L422) | Identical pending, unarchived applications with controlled unpaid and paid records; assigned lecturer and admin | Check queues and ordinary approve/reject paths for both payment states using the test data or a double. | Unpaid applications are not ordinarily decidable or in the paid review queue; authorized decisions on paid applications succeed. Administrative correction is assessed separately. | NOT STARTED |
| P1-008 | - | Lecturer decisions | [decision REST test](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L223) | Paid pending application, assigned and unassigned lecturers, admin | Attempt approval, rejection with/without reason, unauthorized and repeated decisions. | Authorized first decisions persist; rejection requires a reason; unauthorized or repeated decisions do not alter the outcome. | NOT STARTED |
| P1-009 | G03, G09 | Administrative corrections and reassignment | [correction test](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L302) | Admin and unpaid, withdrawn and archived synthetic applications; override policy | Attempt correction and reassignment; inspect state, timestamps, history and stale-version behavior. | Behavior matches approved override policy; timestamps/history are consistent and stale writes do not silently win. | NOT STARTED |
| P1-010 | G09 | Archive, restore and document access | [archive REST test](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L278) | Existing applications and document; approved archived-access policy | Archive and restore; compare viewer and document access for owner, lecturer and admin; try conflicting restore. | Decision/history are preserved; access matches approved policy; conflicting restore is safely rejected. | NOT STARTED |
| P1-011 | - | Duplicate prevention | [MySQL concurrency source](../src/test/java/com/postponementsystem/context/MySQLConcurrencyTest.java#L23) | Disposable MySQL current schema and triggers; one student/offering | Submit overlapping pending applications sequentially and inspect records and errors. | Duplicate active pending applications are rejected; one valid application remains. | NOT STARTED |
| P1-012 | - | Concurrent submissions and decisions | [transaction tests](../src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java#L434) | Disposable MySQL; synchronized independent transactions and synthetic records | Race duplicate submissions and two decisions on the same eligible application; inspect final rows and errors. | At most one duplicate submission and one first decision succeed; final state and history are consistent. | NOT STARTED |
| P1-013 | G05, G13 | Concurrent enrolment and administrators | [concurrency analysis](06-concurrency-analysis.md) | Disposable MySQL; independent transactions, two admins and a student | Race active enrolments with different start dates; separately race permitted admin changes that could remove all enabled admins. | At most one active enrolment remains per student/programme and at least one enabled admin remains. Record exact outcomes and isolation. | NOT STARTED |
| P1-014 | - | Core notifications | [notification test](../src/test/java/com/postponementsystem/service/NotificationServiceTest.java) | Authorized synthetic recipients; isolated notification channel | Trigger core notifications and inspect delivery to authorized and unauthorized clients, including failure handling. | Notifications reach authorized recipients as applicable; delivery failure does not corrupt committed application state. | NOT STARTED |
| P1-015 | G03, G04, G09 | MVC and REST consistency | [permissions matrix](03-permission-matrix.md) | Equivalent synthetic records and role accounts; CSRF tokens | Exercise supported overlapping view, decision, withdrawal and admin operations through MVC and REST. | Shared rules, ownership and resulting state agree; explicitly record operations that exist only in one interface. | NOT STARTED |
| P1-016 | G15 | Persistence and history | [registration snapshot test](../src/test/java/com/postponementsystem/repository/StudentRegistrationManagementTest.java#L132) | Application and registration history; agreed programme-approval policy | Change registrations and decide a programme application; reload records and compare snapshots, links and history. | Historical application data persists; registration consequences match the approved policy. | NOT STARTED |

### Pass 2

**Environment:** disposable local MySQL, local application and dedicated Stripe test-mode account. Use synthetic data, test credentials held outside the repository and test payment methods only; no live Stripe charges. The local design is Checkout redirect and return/session retrieval, without a webhook requirement.

| ID | Finding | Description | Test reference | Preconditions | Procedure | Expected result | Status |
|---|---|---|---|---|---|---|---|
| P2-001 | - | Checkout initiation | [checkout test](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L158) | Payable owned application and test-mode configuration | Initiate checkout and inspect redirect, session association and stored attempt. | A test Checkout session is created for the correct application and amount; attempt is persisted. | NOT STARTED |
| P2-002 | G02, G12 | Successful return and session verification | [session validation tests](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L319) | Owned application and test session; safe mismatch cases | Complete checkout and return; try mismatched owner, session, metadata, amount, currency and incomplete payment. | Only the matching complete paid session confirms payment; invalid cases do not mark it successful. | NOT STARTED |
| P2-003 | G02 | Cancellation | [cancel controller](../src/main/java/com/postponementsystem/controllers/PaymentController.java#L156) | Open test Checkout session | Cancel and return, then inspect application, payment and attempt. | Cancellation does not falsely mark payment successful or decide the application; record the actual local attempt state. | NOT STARTED |
| P2-004 | G02 | Retry and uncertainty | [resume test](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L387) | Test sessions in open, expired and paid/no-return states | Retry checkout and safely simulate timeout/uncertain result. | Existing eligible sessions are handled without duplicate charges; record unresolved states and any unavailable recovery path. | NOT STARTED |
| P2-005 | G01, G08 | Refunds and administrator attribution | [refund tests](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L529) | Succeeded test payment, admin and approved refund policy | Initiate partial/full and duplicate or excess refunds; inspect actor, reservation and terminal reconciliation. | Correct actor and amounts are recorded, duplicate/excess requests are rejected and terminal status is reconciled according to approved policy. | NOT STARTED |
| P2-006 | G10 | Payment-related notifications | [notification failure test](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L204) | Test payment and isolated mail sink | Confirm payment, repeat return and simulate send failure or interruption; inspect notification state and recovery. | No duplicate notification on refresh; payment remains correct on mail failure; recovery follows approved policy. | NOT STARTED |
| P2-007 | G14 | Late payment | [late payment test](../src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java#L93) | Test session and withdrawn/decided application; approved late-payment policy | Complete the test payment after withdrawal or decision, then return and inspect application, payment and communications. | Application is not reopened; financial treatment and notice follow approved policy without assuming automatic refund. | NOT STARTED |
| P2-008 | G12 | Payment ownership and identifier case | [payment detail controller](../src/main/java/com/postponementsystem/controllers/PaymentController.java#L71) | Synthetic users with controlled identifier spelling and separate payment records | Access payment details/returns as owner and non-owner, including case variation. | Unauthorized access is rejected; legitimate owner behavior matches the approved identity policy. | NOT STARTED |

### Pass 3

**Environment:** explicitly authorized Heroku application and PostgreSQL database; record app/release, commit, database version, isolation, test level and whether the target is staging or production. Use synthetic records and an approved safe procedure. Do not reset or modify a shared/production database without explicit authorization.

| ID | Finding | Description | Test reference | Preconditions | Procedure | Expected result | Status |
|---|---|---|---|---|---|---|---|
| P3-001 | G11 | Deployment configuration and migrations | [setup parity tests](../src/test/java/com/postponementsystem/context/DatabaseSetupScriptsTest.java#L84) | Authorized access to target configuration and schema metadata | Inspect deployed release, non-secret configuration, migration state, constraints and installed trigger definitions; compare supported setup/reset definitions. | Deployment matches approved configuration and schema; differences are recorded with impact and no secrets. | NOT STARTED |
| P3-002 | G05, G11 | PostgreSQL integrity | [PostgreSQL concurrency source](../src/test/java/com/postponementsystem/context/PostgresqlConcurrencyTest.java#L49) | Approved safe test records and current deployed schema | Verify duplicate guards, same-value updates, restore conflicts and relevant enrolment constraints. | Approved invariants hold on the deployed database; record trigger behavior and errors. | NOT STARTED |
| P3-003 | G03, G04, G09, G15 | Deployed core workflows | [core verification](#pass-1) | Authorized synthetic accounts and records; agreed relevant policies | Exercise authentication, registration, submission, paid/unpaid decision gate and archive/restore on the deployed app. | Authorized workflows and gate behave as specified; deployment-specific differences are recorded. | NOT STARTED |
| P3-004 | G05, G13 | Deployed concurrency | [concurrency analysis](06-concurrency-analysis.md) | Explicitly authorized, isolated deployed staging with synthetic accounts only and safe concurrency limits | Race duplicate submissions, decisions, enrolments and last-admin changes; never target real accounts. | Invariants hold under recorded deployed isolation; one winning decision/submission and an enabled admin remain. | NOT STARTED |
| P3-005 | G01, G02, G08, G10, G12, G14 | Deployed payment and refund recovery | [payment verification](#pass-2) | Explicit authorization, approved provider mode and safe test transactions | Exercise approved checkout, return, retry, refund and notification recovery paths; inspect persisted results. | Verified outcomes and recovery match approved policies; no local result substitutes for deployed evidence. | NOT STARTED |
| P3-006 | G01, G02 | Webhook behavior | [webhook configuration](../src/main/webapp/WEB-INF/spring-security.xml#L18) | Approved deployment policy and authorization; test events only if enabled | Determine configured webhook state; if explicitly enabled and authorized, verify event handling and recovery with safe test events. | Behavior matches the approved deployment design; a disabled endpoint is not presumed defective or activated by this check. | NOT STARTED |

## Run record template

Create a history file only when actual verification begins. Use a separate item block for every attempted verification ID and append progress entries rather than replacing them. Run-level date, pass, environment and commit apply to every item unless an item explicitly records a more precise value.

```text
# RUN-YYYYMMDD-PASS-NNN
Run ID:
Date:
Pass:
Environment:
Commit:
Verification IDs:
Issues:
Next action:

## Item <verification ID>
Verification ID:
Related finding: Gxx or none
Pass:
Description:
Environment:
Test reference:
Preconditions:
Procedure:
Expected result:
Actual result:
Status:
Evidence:
Run ID:
Date:
Commit:
Notes:

## Progress entry <date and time>
Item IDs:
Observations, status changes, evidence, issues and next action:
```

Use the permitted execution statuses only. An `IN PROGRESS` item may state that the actual result is not yet known. For an interrupted or blocked run, include what was and was not completed; append the final item result after resumption. A rerun gets its own full record, not a modification of the earlier run.

## Execution histories

[History directory](verification-history/) - no run records exist yet. When the first run is created, replace that sentence with a link showing its run ID, pass and date; append later links and keep every earlier link. The directory's `.gitkeep` is only a placeholder, not a run.

## Blocked and deferred items

None recorded. All items are `NOT STARTED`; outstanding policy decisions and environment authorizations have not yet been assessed as execution blockers.

## Outstanding business-rule decisions

* Whether admin creation/correction may override student limits, document requirements, payment eligibility and terminal states (G03/G04).
* Archived-document access and correction timestamp/history semantics (G09); archived/cross-year offering eligibility (G06/G07).
* Whether programme approval changes enrolments/registrations (G15).
* Late-payment notice, refund policy and reconciliation, and notification recovery (G01/G02/G10/G14).
* Identifier case policy (G12) and whether deployed webhooks are desired and authorized; the current local design deliberately disables them.

## Next recommended verification action

**P1-001 - Authentication and role boundaries** is the first unfinished item. Obtain authorization for a disposable local MySQL environment and synthetic accounts, then begin a Pass 1 run without live Stripe. Record the actual environment, commit and result; do not mark the item or pass complete until its full scope is verified.
