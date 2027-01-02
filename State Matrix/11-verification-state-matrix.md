# 11 - Verification state matrix

[Execution register](09-verification-execution-register.md) | [Programme flowchart](10-verification-programme-flowchart.md) | [Application states](01-state-inventory.md) | [Transitions](02-state-transition-matrix.md) | [Permissions](03-permission-matrix.md) | [Findings](08-gap-analysis-report.md)

This is a planned state-based interpretation of the 30 items in the [authoritative register](09-verification-execution-register.md), not a status ledger or a report of test results. The **expected result** is a verification criterion, not a claim about current implementation. A candidate test reference may cover only part of the described item; actual evidence and outcomes belong in an append-only run record. Do not mark an item `PASS` until its complete registered scope is verified in its stated environment.

Use synthetic accounts and records, valid CSRF tokens where required, and a disposable database for destructive or concurrent cases. Actor descriptions distinguish the owner, another student, assigned and unassigned lecturers, and an administrator; multiple roles may coexist. `Active` for an application means not archived, not a separate decision status. Policy-dependent expectations remain `BLOCKED` until the relevant decision is made; their unknown outcome is not automatically a software failure.

## Flowchart and state-transition diagrams

Open this file in Markdown Preview to render the Mermaid diagrams. The [programme flowchart](10-verification-programme-flowchart.md) also contains the complete 16/8/6 verification sequence. The diagrams below summarize representative application behavior and do not replace the detailed cases, establish test results, or show every possible transition.

### Core application flow

Pass 1 verifies the payment gate with controlled records or test doubles, without contacting live Stripe. An administrative correction is a separate operation and must not be confused with an ordinary lecturer decision.

```mermaid
flowchart TD
    Start["Student submits own application"] --> Validate{"Registration, reason and document valid?"}
    Validate -- "No" --> Reject["Reject submission; no partial application"]
    Validate -- "Yes" --> Pending["Pending application; payment obligation created"]
    Pending --> Withdraw{"Owner withdraws while pending?"}
    Withdraw -- "Yes" --> Withdrawn["Withdrawn"]
    Withdraw -- "No" --> Paid{"Payment confirmed?"}
    Paid -- "No" --> Waiting["Remain pending; ordinary decision blocked"]
    Paid -- "Yes" --> Actor{"Assigned lecturer or administrator?"}
    Actor -- "No" --> Denied["Ordinary decision denied"]
    Actor -- "Yes" --> Decision{"Approve or reject with reason?"}
    Decision -- "Approve" --> Approved["Approved"]
    Decision -- "Reject" --> Rejected["Rejected"]
```

### Application decision states

The normal decision path requires a paid, pending, unarchived application and an authorized decision-maker; rejection also requires a reason. The correction arrows are examples of a separate admin-only path, not an exhaustive set of corrections. Its override policy remains unresolved.

```mermaid
stateDiagram-v2
    [*] --> Pending: submission
    Pending --> Approved: paid authorized approval
    Pending --> Rejected: paid authorized rejection with reason
    Pending --> Withdrawn: owner withdrawal
    Approved --> Pending: admin correction example
    Rejected --> Approved: admin correction example
    Withdrawn --> Pending: admin correction example
```

### Programme and child decisions

The parent summary is derived from its persisted child statuses; it is not itself a stored transition. The diagram shows representative outcomes, not every correction or recalculation.

```mermaid
stateDiagram-v2
    [*] --> Pending: parent and pending children created
    Pending --> InProgress: some children decided and some pending
    Pending --> Approved: all active children approved
    Pending --> Rejected: all active children rejected
    Pending --> Withdrawn: all children withdrawn
    InProgress --> Approved: all active children approved
    InProgress --> Rejected: all active children rejected
    InProgress --> PartlyApproved: no pending children and mixed decisions
    state "Decided (partly approved)" as PartlyApproved
```

### Archive overlay

Archive is independent of the four decision states: archiving or restoring does not itself change the underlying decision. A restore may be rejected when it conflicts with another pending application.

```mermaid
stateDiagram-v2
    [*] --> NotArchived: application created
    NotArchived --> Archived: admin archives
    Archived --> NotArchived: admin restores if allowed
```

### Payment states

This diagram concerns the payment obligation, not the separate attempt state. The browser cancel return does not itself mark the payment cancelled. Failure/cancellation handlers and recovery paths must be assessed according to the actual configured integration; webhooks are currently disabled.

```mermaid
stateDiagram-v2
    [*] --> PENDING: obligation created
    PENDING --> PROCESSING: checkout attempt reserved
    PROCESSING --> SUCCEEDED: verified paid session
    PROCESSING --> EXPIRED: expired unpaid session
    PROCESSING --> FAILED: failure handler
    PROCESSING --> CANCELLED: cancellation handler
    EXPIRED --> PROCESSING: new attempt reserved
    FAILED --> PROCESSING: new attempt reserved
    CANCELLED --> PROCESSING: new attempt reserved
```

### Payment attempt states

Attempt status is stored separately from the payment obligation. Normal browser cancellation does not mark an attempt cancelled; failed and cancelled handlers are on the inactive webhook path.

```mermaid
stateDiagram-v2
    [*] --> PENDING: attempt reserved
    PENDING --> PAID: verified paid session
    PENDING --> EXPIRED: expired unpaid session
    PENDING --> FAILED: failure handler
    PENDING --> CANCELLED: cancellation handler
    EXPIRED --> PAID: later verified paid session
    FAILED --> PAID: later verified paid session
    CANCELLED --> PAID: later verified paid session
```

### Refund and lecturer-notification states

These are separate persisted dimensions. A refund submitted to the provider is not necessarily successful; an administrator can request a verified Stripe status check, while webhook event processing remains disabled. Notification delivery failure does not reverse payment success; an administrator can record a manually checked outcome for an interrupted claim, without automatic retry.

```mermaid
stateDiagram-v2
    [*] --> PENDING: admin reserves refund
    PENDING --> PROCESSING: refund ID recorded
    PENDING --> SUCCEEDED: verified manual status check
    PENDING --> FAILED: verified manual status check
    PENDING --> CANCELLED: verified manual status check
    PROCESSING --> SUCCEEDED: verified manual status check
    PROCESSING --> FAILED: verified manual status check
    PROCESSING --> CANCELLED: verified manual status check
```

```mermaid
stateDiagram-v2
    [*] --> PENDING: payment record created
    PENDING --> CLAIMED: succeeded payment notification claimed
    CLAIMED --> SENT: delivery succeeds
    CLAIMED --> FAILED: delivery fails
    CLAIMED --> SENT: admin confirms delivery after worker stops
    CLAIMED --> FAILED: admin records manual follow-up after worker stops
```

### Enrolment and registration

`ACTIVE` is the identified persisted state for each of these separate dimensions. Registration replacement deletes old registration rows and creates selected active rows; an enrolment year can be updated. No general enrolment-status transition is claimed.

```mermaid
stateDiagram-v2
    [*] --> ActiveEnrollment: enrolment created
    ActiveEnrollment --> ActiveEnrollment: programme year changed
    state "ACTIVE enrolment" as ActiveEnrollment
```

```mermaid
stateDiagram-v2
    [*] --> ActiveRegistration: module registered
    ActiveRegistration --> [*]: registration removed by replacement
    state "ACTIVE registration" as ActiveRegistration
```

## Pass 1 - local MySQL without live Stripe

Use a locally running application and disposable MySQL. Keep mail and document storage safely isolated. For payment eligibility, use controlled payment records or a gateway double; do not call live Stripe or bypass the gate.

| Verification ID | Starting state | Test data | Actor | Permission boundary | Action | Expected result | Failure condition | Persistence | Evidence |
|---|---|---|---|---|---|---|---|---|---|
| P1-001 | Signed-out, then signed-in sessions; enabled role accounts | Synthetic student, lecturer and admin; protected MVC/REST URLs; valid and missing CSRF tokens | Unauthenticated client; student; lecturer; admin | Anonymous cannot enter protected operations; roles cannot use routes outside their authority; mutations require CSRF | Sign in/out; call protected routes as each role and submit mutations with/without CSRF | Allowed routes succeed; unauthorized requests and missing CSRF are rejected | Protected access or mutation succeeds without the required authentication, authority or CSRF | Rejected mutations leave business records unchanged; logout ends the session | [Security/REST test sources](07-test-coverage-analysis.md); sanitized responses and session evidence |
| P1-002 | Enabled/disabled accounts; isolated last enabled admin | Synthetic admin and non-admin accounts, including a separate last-admin setup | Admin; non-admin | Only admin manages accounts; self and last-admin protection apply | Create, enable, disable and delete; attempt self and last-admin changes | Permitted changes persist; unauthorized or protected changes are rejected | Non-admin manages users, self protection fails, or no enabled admin remains | Successful account changes persist; rejected changes leave accounts unchanged | [Account service](../src/main/java/com/postponementsystem/service/UserAccountServiceImpl.java#L118); before/after account state |
| P1-003 | Student has no or existing active enrolment; programme/offering active or archived | Student, programme/year, matching and cross-year active offerings, archived offerings | Admin; student as negative management actor | Admin manages enrolment/registration; student cannot change others' records | Enrol, register, replace; try duplicate, archived and cross-year selections | Valid selection persists; one active enrolment per student/programme; disputed archive/year behavior follows approved policy | Duplicate active enrolment or a confirmed invalid selection persists; unauthorized management succeeds | Valid enrolment/registration changes persist; rejected or rolled-back selections leave no partial set | [Registration tests](../src/test/java/com/postponementsystem/repository/StudentRegistrationManagementTest.java#L66); G05-G07 in [findings](08-gap-analysis-report.md) |
| P1-004 | No application for selected eligible registrations | Owner and another student, registered offerings, assigned lecturer, valid/invalid synthetic PDF and reasons | Owner student; non-owner student | Student submits only for self; valid registration, reason and supporting document required | Submit module and programme applications; try invalid registration, reason, PDF and ownership | Valid submission creates pending application(s) and obligation; invalid submission is rejected | Unauthorized/invalid submission is accepted or valid submission leaves partial state | Commit pending record(s), associated document/links and payment obligation together; rejection leaves no partial records | [Submission transaction tests](../src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java#L133); synthetic request and database evidence |
| P1-005 | Student at active module/programme limits; no admin-created application for the test case | Student with three active module applications and one programme application; admin; document/no-document cases | Student; admin | Student limits apply; admin creation is admin-only; exception policy is undecided | Attempt additional student submission and administrative creation with/without document | Excess student submission rejected; admin result evaluated only against approved exception policy | Student limit is exceeded or a confirmed admin rule is violated; missing policy is a blocker | Rejected submission creates no application/obligation; permitted admin creation persists | [Admin REST test](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L320); G04 |
| P1-006 | Own pending individual and programme children; other pending and already-decided applications | Owner, another student, programme with pending and decided children | Owner student; non-owner student | Owner may withdraw own pending individual or remaining pending group children; no general student edit route established | Inspect editing options; withdraw own pending records; attempt non-owner and decided-record withdrawal | Permitted records become withdrawn; decided children stay decided; editing is assessed against approved policy | Non-owner/decided record changes, group changes decided children, or approved edit policy is violated | Successful withdrawal and timestamp persist; rejected actions leave records unchanged | [Withdrawal service](../src/main/java/com/postponementsystem/service/PostponementServiceImpl.java#L720); [REST tests](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L278) |
| P1-007 | Two pending, active applications: one unpaid, one paid via controlled records | Separate equivalent records, assigned lecturer, unassigned lecturer and admin | Assigned/unassigned lecturer; admin | Ordinary decision requires paid, pending, active and assigned lecturer or admin; correction is separate | Inspect lecturer queue; attempt approve/reject on unpaid and paid records | Unpaid is absent from paid review queue and cannot be ordinarily decided; authorized paid decision succeeds | Unpaid decision succeeds, unpaid appears in paid queue, or eligible authorized decision is refused | Unpaid decision state remains pending; successful paid decision persists once | [Eligibility test](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L422); queue and database observations |
| P1-008 | Paid, active pending applications; separate already-decided record | Assigned/unassigned lecturers, admin, approval and rejection fixtures | Assigned lecturer; unassigned lecturer; admin | Assigned lecturer or admin may decide; rejection needs reason; ordinary decision is one-time | Approve; reject with/without reason; try unassigned and repeated decisions | First authorized decision persists; missing reason, unauthorized and repeated decisions are rejected | Unauthorized/reasonless/repeated decision changes the result | One decision and its history persist; rejected attempts do not change outcome | [Decision REST tests](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L223); sanitized responses and history |
| P1-009 | Unpaid, withdrawn and archived applications; current and stale versions | Admin, non-admin, alternative lecturer, correction reason; approved override policy | Admin; lecturer/student as negative actors | Only admin corrects/reassigns; ordinary decision gate is not assumed to govern correction | Correct/reassign; compare timestamps, history and stale-version behavior | Authorized behavior and timestamps follow approved policy; stale writes do not silently win | Non-admin correction succeeds, stale write silently overwrites, or confirmed policy/history is violated | Successful correction/reassignment and audit history persist; rejected stale changes do not | [Correction REST test](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L302); G03/G09 |
| P1-010 | Active and archived applications, including an archived pending application with a conflicting active pending record | Owner, assigned lecturer, admin, document; approved archived-access policy | Admin; owner; assigned lecturer; unrelated student | Admin archives/restores; record/document access follows approved archived policy | Archive and restore; compare viewer/download access; attempt conflicting restore | Decision/history survive archive/restore; access follows policy; conflicting restore rejected | Decision/history lost, unauthorized access violates confirmed policy, or conflict is restored | Archive overlay changes only on successful archive/restore; failed restore leaves records unchanged | [Archive REST test](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L278); G09/G11 |
| P1-011 | No pending duplicate, then one pending active application for a student/offering | Registered owner, active offering, duplicate submission data, MySQL guards | Owner student | Owner submits own eligible application; overlapping pending submission is forbidden | Submit the same eligible application sequentially twice | First succeeds; overlapping pending duplicate is rejected | More than one conflicting active pending application persists | One valid application/obligation persists; rejected duplicate adds no partial records | [MySQL concurrency source](../src/test/java/com/postponementsystem/context/MySQLConcurrencyTest.java#L23); installed guards and row counts |
| P1-012 | No duplicate; separate paid pending decision record | Owner, assigned lecturer/admin; independent synchronized transactions on disposable MySQL | Student requests; assigned lecturer/admin requests | Each actor must be authorized; concurrent requests must respect duplicate and one-decision invariants | Race duplicate submissions and, separately, two ordinary decisions | At most one submission and one first decision succeed; final state/history agree | Conflicting duplicates or two successful first decisions persist | One winning transition per race; failed transaction leaves no partial business records | [Transaction tests](../src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java#L434); transaction outcomes and database snapshots |
| P1-013 | Student without active enrolment; isolated environment with two enabled admins | Same student/programme with different start dates; two synthetic admins; independent transactions | Two admins | Admins manage records but active enrolment and last-enabled-admin invariants must hold | Race enrolments; separately race permitted changes to the other admin | At most one active enrolment and at least one enabled admin remain | Two active enrolments or no enabled admin remain | Record committed rows and isolation; unsuccessful transactions leave no partial updates | [Concurrency analysis](06-concurrency-analysis.md); G05/G13, sanitized transaction evidence |
| P1-014 | Eligible event and notification recipients; functioning and failing isolated delivery channel | Authorized recipient, unauthorized client, synthetic event and isolated channel | Authorized recipient; unauthorized client; system event producer | Only targeted/authorized clients receive events | Trigger a core event; observe subscribers; inject delivery failure | Authorized recipients receive applicable events; unauthorized clients do not; failed delivery does not undo committed state | Event leaks to unauthorized client or delivery failure corrupts committed application state | Committed application state remains; in-memory notification is not assumed durable | [NotificationServiceTest](../src/test/java/com/postponementsystem/service/NotificationServiceTest.java); sanitized delivery observations |
| P1-015 | Equivalent own/other and paid/unpaid pending records for each supported interface | Student, assigned/unassigned lecturers, admin; equivalent MVC/REST fixtures and CSRF tokens | Student; assigned/unassigned lecturer; admin | Same ownership/role/gate rules apply to overlapping routes; interface-only operations are identified | Compare supported view, decision, withdrawal and admin operations across interfaces | Equivalent operations enforce equivalent rules and persist equivalent outcomes; unavailable routes are documented | Equivalent supported routes differ on authorization or committed outcome without approved reason | Each permitted operation persists equivalent state; denied attempts cause no business mutation | [Permissions matrix](03-permission-matrix.md); paired MVC/REST responses and database state |
| P1-016 | Existing application snapshots/history and registrations; programme awaiting decisions | Student, registered offerings, admin/assigned lecturer; approved programme-approval policy | Admin for replacement; assigned lecturer/admin for decision | Admin changes registration; only authorized actor decides paid pending application | Replace registration, decide programme children, reload application snapshots and history | Historic application data remains; registration consequences match approved policy | Snapshot/history lost or approved programme-approval rule violated; unresolved policy is a blocker | Registration changes persist as permitted; application snapshots/history remain available | [Snapshot test](../src/test/java/com/postponementsystem/repository/StudentRegistrationManagementTest.java#L132); G15 |

## Pass 2 - local MySQL and Stripe test mode

Use a dedicated Stripe test account and synthetic fixtures, never live charges. The expected local mechanism is Checkout redirect and server-side return/session retrieval; webhooks are not a local prerequisite.

| Verification ID | Starting state | Test data | Actor | Permission boundary | Action | Expected result | Failure condition | Persistence | Evidence |
|---|---|---|---|---|---|---|---|---|---|
| P2-001 | Owner's active pending application with unpaid obligation and no usable session | Student owner, another student, test-mode payment method | Owner student; non-owner student | Only owner initiates checkout for own payable application | Start checkout; inspect redirect and session/attempt association | Correct test Checkout session and amount are associated with the application | Non-owner starts checkout or session has wrong amount/association | Payment enters processing and one pending attempt/session association persists | [Checkout test](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L158); sanitized test-mode session and attempt |
| P2-002 | Open checkout or completed paid session; separate incomplete/mismatched cases | Owner/non-owner, valid and mismatched session, amount, currency and metadata | Owner student; non-owner student | Only owner can confirm own associated session; server validates provider session | Complete checkout and return; try owner/session/amount/currency/metadata/incomplete mismatches | Matching complete paid session confirms payment; invalid cases do not | Invalid or unauthorized return marks payment successful, or a valid paid return is rejected | Valid return persists succeeded payment and paid attempt; invalid cases do not mark success | [Validation tests](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L319); sanitized session verification and rows |
| P2-003 | Open test Checkout session and unpaid/processing local payment | Owner, open test session | Owner student | Owner may return/cancel own checkout; cancellation is not proof of payment | Cancel and return; inspect application, payment and attempt | No false payment success or application decision; record actual attempt state | Cancellation marks payment succeeded or decides the application | Application decision remains unchanged; do not assume cancel changes attempt status | [Cancel controller](../src/main/java/com/postponementsystem/controllers/PaymentController.java#L156); response and before/after rows |
| P2-004 | Open, expired or paid/no-return sessions; separate uncertain timeout | Owner, test sessions, safe timeout simulation | Owner student; system retrieves test session | Owner retries own payable application; no duplicate charge or unauthorized confirmation | Retry each case and simulate uncertainty | Open session reused; expired unpaid may be replaced; matching paid session can be recovered while payable; unresolved cases recorded | Duplicate charge, invalid confirmation or an agreed recovery requirement is violated | Attempts/payment reflect verified outcomes; uncertainty must not be recorded as false success | [Resume test](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L387); sanitized provider and local history |
| P2-005 | Successful test payment; separately no refund and pending/processing refund | Admin/non-admin, partial/full amounts, duplicate/excess request, approved refund policy | Admin; student/lecturer as negative actors | Only admin initiates; amount cannot exceed available balance or duplicate in-flight reservation | Initiate refunds and inspect administrator attribution, reservation and reconciliation | Correct actor/amount recorded, prohibited reservations rejected, terminal result follows approved reconciliation policy | Unauthorized or excessive refund, incorrect actor, false terminal success, or confirmed reconciliation rule violated | Reservation and provider ID persist without assuming submission equals success; terminal state recorded only on confirmation | [Refund tests](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L529); G01/G08 and sanitized test-mode refund |
| P2-006 | Successful payment with notification PENDING; separate send-failure/interruption cases | Owner, assigned lecturer, isolated mail sink, test session | Owner student; system notification sender; lecturer recipient | Notification targets the relevant authorized lecturer; refresh must not duplicate delivery | Confirm payment, repeat return, simulate mail failure/interruption and inspect recovery | Successful mail is not duplicated; payment stays succeeded on failure; recovery matches approved policy | Duplicate mail, corrupted payment, unauthorized disclosure or violation of confirmed recovery policy | Notification claim/outcome recorded; succeeded payment is not rolled back; actual unresolved claim recorded | [Notification failure test](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L204); mail sink and notification status |
| P2-007 | Test Checkout session open; application subsequently withdrawn or decided | Owner, separate withdrawn/approved/rejected fixtures, approved late-payment policy | Owner student; system validates return | Owner confirms own session; payment must not reopen an existing decision or withdrawal | Complete test payment after withdrawal/decision and return | Application remains withdrawn/decided; notice and financial treatment follow approved policy | Application reopens or confirmed late-payment policy is violated; absent policy is a blocker | Payment outcome may persist after validation; prior application decision remains unchanged | [Late-payment test](../src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java#L93); G14 |
| P2-008 | Existing payment belongs to owner; controlled identifier-case variants | Owner, non-owner and principal spelling variants; separate payment records | Owner student; non-owner student; admin for API where allowed | Owner accesses own payment; admin API bypass is distinct; non-owner denied | Request details/returns as each actor including case variation | Unauthorized access rejected; legitimate owner behavior follows approved identity policy | Non-owner obtains payment access or confirmed identity policy is violated | Read access does not mutate payment; invalid return cannot mark success | [Payment controller](../src/main/java/com/postponementsystem/controllers/PaymentController.java#L71); G12 and sanitized responses |

## Pass 3 - authorized Heroku and PostgreSQL

Use authorized deployed access, approved synthetic records and recorded environment details. Concurrency and last-admin changes require isolated deployed staging. No local or HSQL result establishes a deployed outcome; webhook event testing is conditional on explicit policy and authorization.

| Verification ID | Starting state | Test data | Actor | Permission boundary | Action | Expected result | Failure condition | Persistence | Evidence |
|---|---|---|---|---|---|---|---|---|---|
| P3-001 | Deployed release and PostgreSQL schema of unknown verified state | Authorized read-only deployment/configuration and schema metadata; no secrets | Authorized verification operator | Operator may inspect only approved metadata; no unapproved deployment or schema mutation | Inspect release, non-secret configuration, migrations, constraints and installed triggers; compare supported definitions | Configuration/schema match approved deployment; differences and impact recorded | Confirmed deployed configuration/schema deviates from approved baseline | Inspection makes no application or schema changes | [Setup parity test source](../src/test/java/com/postponementsystem/context/DatabaseSetupScriptsTest.java#L84); sanitized deployed metadata, G11 |
| P3-002 | Deployed current-schema PostgreSQL with approved isolated test records | Synthetic student/offering, pending and archived conflicting applications; approved safe transactions | Authorized operator; student/admin via approved paths | Use only authorized test records; duplicate and restore protections apply | Check duplicate guard, same-value update, conflicting restore and enrolment constraints | Approved invariants hold; actual trigger effects and errors are recorded | Confirmed invariant is violated or conflicting pending records persist | Permitted test changes commit only as authorized; rejected conflicts do not create invalid records | [PostgreSQL test source](../src/test/java/com/postponementsystem/context/PostgresqlConcurrencyTest.java#L49); sanitized deployed transaction evidence |
| P3-003 | Deployed sessions, registration and active pending paid/unpaid applications | Authorized synthetic student, assigned lecturer, admin; document and controlled payment records | Unauthenticated client; student; assigned lecturer; admin | Roles/ownership and paid ordinary-decision gate apply in deployment | Exercise login, registration, submission, paid/unpaid decision and archive/restore | Authorized deployed workflows and gate match approved rules | Unauthorized operation or unpaid ordinary decision succeeds, or confirmed workflow fails | Valid changes persist on deployed PostgreSQL; rejected operations do not mutate records | [Core item definitions](09-verification-execution-register.md#pass-1); sanitized deployed responses and rows |
| P3-004 | Isolated deployed staging; no duplicate application/enrolment and at least two synthetic enabled admins | Synchronized independent transactions, synthetic student/lecturers/admins and safe concurrency limits | Student; assigned lecturer/admin; two admins | Only authorized test actors act; never affect real accounts; last-admin invariant remains | Race duplicate submissions, decisions, enrolments and synthetic last-admin changes | At most one conflicting submission/decision, at most one active enrolment and at least one enabled admin remain | Conflicting winners, duplicate active enrolments or zero enabled admins | Committed staging rows and history reflect winners; failed operations leave no partial state | [Concurrency analysis](06-concurrency-analysis.md); deployed isolation and transaction observations |
| P3-005 | Deployed unpaid/processing and successful-payment fixtures with approved provider mode | Authorized owner/admin, safe test transactions, isolated notification recipient and approved financial policies | Owner student; admin; system return/recovery | Only owner pays/returns; only admin refunds; no unapproved real transaction | Exercise approved checkout, return, retry, refund and notification recovery | Deployed verified outcomes and recovery match approved policies; no local result is substituted | Unauthorized financial operation, false payment/refund success or confirmed recovery rule violation | Verified payment/refund/notification states persist as observed; no terminal refund status assumed from submission | [Payment item definitions](09-verification-execution-register.md#pass-2); sanitized deployed/provider evidence |
| P3-006 | Deployed webhook policy/configuration known or awaiting authorization | Authorized non-secret configuration access; safe test event only if enabled and authorized | Authorized operator; external event sender only when approved | Do not activate webhooks; event tests require explicit policy and authorization | Determine configured state; conditionally test event handling and recovery | Disabled endpoint is acceptable when approved; enabled authorized handling follows approved design | Configured/observed behavior violates the approved design; missing decision/access is a blocker | Inspection does not change configuration; any approved event outcome is recorded without assuming delivery | [Webhook security configuration](../src/main/webapp/WEB-INF/spring-security.xml#L18); sanitized deployed configuration/event evidence |

## Evidence and operator responsibilities

The operator inspects existing source and tests, identifies missing automation, prepares safe fixtures, and executes available authorized checks systematically rather than requiring the user to run each item. Request user input only for access, authorization or unresolved business policy that cannot be determined from the repository. No MySQL, Tomcat, Stripe or Heroku access is asserted here. Record actual test level, environment, commit, evidence and outcomes in the [register and run history](09-verification-execution-register.md); never fabricate results.

The register points to [PostgresqlConcurrencyTest](../src/test/java/com/postponementsystem/context/PostgresqlConcurrencyTest.java) for deployed integrity checks, but that test uses the retired legacy `registration` table. Its compatibility with the current normalized schema is unverified; inspect and adapt the verification approach before relying on it, without treating its existence as deployed coverage.

Static inspection is not runtime verification. An existing test definition does not prove a pass; HSQL does not prove MySQL, local MySQL does not prove PostgreSQL/Heroku, and Stripe test mode is not live payment processing. Pass 1 does not require live Stripe, local verification does not enable webhooks, and destructive/concurrency checks use disposable databases. Unknown policy is `BLOCKED` pending a decision.
