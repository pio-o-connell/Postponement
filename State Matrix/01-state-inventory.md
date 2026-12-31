# 01 — State inventory

## Scope and counting

Audited `master` at `4ec757e8f954e21a55bca5577d93570280ea5272`. The working tree was clean at the baseline. This is a static audit, not a claim that every deployed database has this schema. The eight reports use the same finding IDs; see [08](08-gap-analysis-report.md). The user-selected output directory supersedes the specification's suggested `docs/state-analysis/`.

There are **22 JPA entity classes**, including `PostponementDocument`, a second mapping to `postponements`, not a separate table. The inventory below counts **49 observed named state values across 16 independent dimensions**, counting identical labels separately in different dimensions. It includes derived and dormant values; it does not assert that all are reachable in the live application. Presence/absence is counted only where it is meaningful to a workflow. It is not a count of all possible combinations.

The entities without an independently identified lifecycle include `PostponementDocument`, `PostponementHistory` (event log, not current state), `UserRole`, `AcademicYear`, `AcademicSemester`, `ProgrammeYear`, `ProgrammeModule`, and `PostponementAcademicLink`. `LecturerNotification` and `RegistrationChoice` are supporting objects rather than JPA entities. Explicit statuses are unconstrained strings in several tables; unknown database values are possible and are not newly invented states here.

Evidence abbreviations used below:

* **A**: [Postponement/default, labels](../src/main/java/com/postponementsystem/domain/Postponement.java#L107), [submission and decision](../src/main/java/com/postponementsystem/service/PostponementServiceImpl.java#L153), [withdraw/correct/archive](../src/main/java/com/postponementsystem/service/PostponementServiceImpl.java#L720).
* **G**: [ProgrammeApplication.getOverallStatus](../src/main/java/com/postponementsystem/domain/ProgrammeApplication.java#L227), derived from module outcomes, not a persisted parent status.
* **P**: [Payment](../src/main/java/com/postponementsystem/domain/Payment.java#L19), [PaymentServiceImpl](../src/main/java/com/postponementsystem/service/PaymentServiceImpl.java#L35), [PaymentJpaRepository](../src/main/java/com/postponementsystem/repository/PaymentJpaRepository.java#L80).
* **R**: [Refund](../src/main/java/com/postponementsystem/domain/Refund.java#L17), [reserve/submit/status](../src/main/java/com/postponementsystem/repository/PaymentJpaRepository.java#L295), [disabled webhook](../src/main/webapp/WEB-INF/spring-security.xml#L18).
* **N**: [notification claim and completion](../src/main/java/com/postponementsystem/repository/PaymentJpaRepository.java#L158), [controller delivery](../src/main/java/com/postponementsystem/controllers/PaymentController.java#L123).
* **W**: [webhook event](../src/main/java/com/postponementsystem/domain/StripeWebhookEvent.java#L18), [processor](../src/main/java/com/postponementsystem/service/PaymentServiceImpl.java#L175); endpoint is disabled.
* **E**: [enrol/register/replace](../src/main/java/com/postponementsystem/service/AcademicStructureService.java#L127), [registration replacement](../src/main/java/com/postponementsystem/service/AcademicStructureService.java#L354).
* **U**: [account management](../src/main/java/com/postponementsystem/service/UserAccountServiceImpl.java#L99); **C**: [student archive](../src/main/java/com/postponementsystem/service/StudentServiceImpl.java#L77), [lecturer archive](../src/main/java/com/postponementsystem/service/LecturerServiceImpl.java), [academic archives](../src/main/java/com/postponementsystem/service/AcademicStructureService.java#L208).
* Tests: [transaction cases](../src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java#L133), [payment cases](../src/test/java/com/postponementsystem/service/PaymentProcessingTest.java#L157), [registration cases](../src/test/java/com/postponementsystem/repository/StudentRegistrationManagementTest.java#L66), [REST cases](../src/test/java/com/postponementsystem/rest/RestApiTest.java#L199). These tests were inspected, **not run** in this audit.

## State values

`Entry / exit` states who makes a state observable and what can leave it; `—` means no active transition was identified, not that direct database writes are impossible.

| Entity / dimension | State and database representation | Created by; entry / exit | Evidence |
|---|---|---|---|
| Application | Pending, `Approved='False'` | Student/admin submission; decision, withdrawal, correction, archive overlay | A; transaction and REST tests |
| Application | Approved, `Approved='True'` | Assigned lecturer/admin paid decision or admin correction; correction or archive overlay | A |
| Application | Rejected, `Approved='Rejected'` | Paid decision with reason or admin correction; correction or archive overlay | A |
| Application | Withdrawn, `Approved='Withdrawn'` | Owner withdraws pending or admin corrects; admin correction or archive overlay | A |
| Application archive overlay | Active, `Archived_At IS NULL` | Creation/restore; archive | A |
| Application archive overlay | Archived, timestamp non-null | Admin archive; restore; underlying approval remains | A |
| Programme aggregate | Pending, derived | Zero modules or all non-withdrawn pending; recompute after child changes | G |
| Programme aggregate | In progress, derived | Some pending but not all active children pending; child changes | G |
| Programme aggregate | Approved, derived | All non-withdrawn children approved; child changes | G |
| Programme aggregate | Rejected, derived | All non-withdrawn children rejected; child changes | G |
| Programme aggregate | Withdrawn, derived | All children withdrawn; child changes | G |
| Programme aggregate | Decided (partly approved), derived | No pending, mixed decided outcomes; child changes | G |
| Payment | PENDING, `Payment_Status` | Obligation creation; checkout reservation | P |
| Payment | PROCESSING | Reservation; paid, expired, failed, cancelled where corresponding method runs | P |
| Payment | SUCCEEDED | Verified paid complete session; no normal reversal of payment status | P |
| Payment | FAILED | Failure handler; later reservation/paid confirmation | P, W |
| Payment | EXPIRED | Expired unpaid session on retry or handler; later reservation/paid confirmation | P |
| Payment | CANCELLED | Failure handler; normal browser cancellation does not call it | P |
| Payment attempt | PENDING, `Attempt_Status` | Reserve attempt; attach session, paid or failure | P |
| Payment attempt | PAID | Verified session; already-paid attempt is not downgraded by failure handler | P |
| Payment attempt | FAILED | Failure handler; paid confirmation may still supersede if payment not already succeeded | P |
| Payment attempt | EXPIRED | Expired unpaid session; new attempt or later paid confirmation | P |
| Payment attempt | CANCELLED | Failure handler; no state change on ordinary cancel return | P |
| Refund | PENDING, `Refund_Status` | Admin reserves; Stripe ID submitted or reconciliation required on error | R |
| Refund | PROCESSING | Stripe refund ID recorded; terminal status only via dormant event processor found | R |
| Refund | SUCCEEDED | Verified refund event processing, currently unreachable over configured HTTP; terminal guard | R |
| Refund | FAILED | Verified refund event processing, currently inactive | R |
| Refund | CANCELLED | Verified refund event processing, currently inactive | R |
| Lecturer email notification | PENDING, `Lecturer_Notification_Status` | Payment record creation; successful-payment return may claim | N |
| Lecturer email notification | CLAIMED | Atomic claim; sent/failed or remains claimed if process terminates | N |
| Lecturer email notification | SENT | All notifications succeeded; no retry transition identified | N |
| Lecturer email notification | FAILED | Notification failure; no retry transition identified | N |
| Stripe event | RECEIVED, `Processing_Status` | Dormant processor receives event; processed/failed path | W |
| Stripe event | PROCESSED | Dormant processor handles event; duplicate is ignored | W |
| Stripe event | FAILED | Dormant failure path; transaction rollback may affect persistence | W |
| Programme enrolment | ACTIVE, `Enrollment_Status` | Admin enrols or replacement creates it; year can change; no status-change path identified | E; registration tests |
| Module registration | ACTIVE, `Registration_Status` | Admin registers/replaces; replacement physically deletes records | E; registration tests |
| User account | Enabled, `users.ENABLED` | Admin create/update; disable/delete subject to self/admin checks | U |
| User account | Disabled | Admin create/update; enable/delete | U |
| Student record | Active, `Archived_At IS NULL` | Create/restore; remove archives if referenced, otherwise deletes | C |
| Student record | Archived, timestamp non-null | Remove referenced student; restore | C |
| Lecturer record | Active, `Archived_At IS NULL` | Create/restore; removal can archive if referenced | C |
| Lecturer record | Archived | Remove referenced lecturer; restore | C |
| Academic programme | Active, `Archived_At IS NULL` | Create/restore; removal archives in-use programme, else deletes | C |
| Academic programme | Archived | Remove in-use programme; restore | C |
| Module offering | Active, `Archived_At IS NULL` | Create/restore; removal archives in-use offering, else deletes | C |
| Module offering | Archived | Remove in-use offering; restore | C |
| Module catalogue | Active, `Archived_At IS NULL` | Catalogue creation; no independent state-changing route identified | [ModuleCatalogue](../src/main/java/com/postponementsystem/domain/academic/ModuleCatalogue.java) |
| Module catalogue | Archived | Column exists; application path to set it not established | same; UNVERIFIED |

`Archived` is an overlay, not a fifth stored application decision. Document-received, payment-succeeded and assigned-lecturer fields are independent milestones, not automatically separate persisted application statuses. `PENDING_REVIEW` and `UNDER_REVIEW` appear in the older [payment specification](../implementations/Application%20and%20Payment%20Integration%20Specification.md#L250), but are not claimed as current stored states.

## Repository baseline and component inventory

The application is a Spring MVC/JSP and REST WAR with Spring Security, JPA/Hibernate, Spring transactions, Stripe and optional Google Drive. [root-context.xml](../src/main/webapp/WEB-INF/root-context.xml) wires service/repository scans, a URL-selected datasource, JPA with schema generation disabled, and the transaction manager; [mvc-dispatcher-servlet.xml](../src/main/webapp/WEB-INF/mvc-dispatcher-servlet.xml) scans controllers, configures views and excludes the webhook controller; [web.xml](../src/main/webapp/WEB-INF/web.xml), [pom.xml](../pom.xml) and [security configuration](../src/main/webapp/WEB-INF/spring-security.xml) provide the deployment/build/security baseline.

* **MVC controllers:** Academic, Assignment, Home, Lecturer, Login, Module, Payment, Postponement, PostponementAdmin, Programme, RoleDashboard, Student, StudentPortal and UserAccount. **REST controllers:** Notification, StripeWebhook, LecturerRest, ModuleRest, PaymentRest, PostponementRest, ProgrammeApplicationRest, ProgrammeRest and StudentRest. `StripeWebhookController` exists in source but is not registered for normal HTTP handling. `HerokuMain` is a launcher and `RestExceptionHandler` is advice, not a controller. Source: [controllers](../src/main/java/com/postponementsystem/controllers/), [REST controllers](../src/main/java/com/postponementsystem/controllers/rest/).
* **Service components and contracts:** AcademicStructureService, GoogleDriveDocumentStorage, LecturerService/Impl, MailService, NotificationService, PaymentService/Impl, PostponementService/Impl, StripeGateway/Impl, StudentService/Impl and UserAccountService/Impl; PostponementNotificationEvent is the event payload. Source: [services](../src/main/java/com/postponementsystem/service/).
* **Persistence:** AbstractJpaRepository, AcademicJpaRepository, LecturerDAO/JpaRepository, PaymentDAO/JpaRepository, PostponementDAO/JpaRepository, StudentDAO/JpaRepository and UserAccountDAO/JpaRepository; DatabaseDialects, HerokuDataSourceFactory and MySQL57Dialect support configuration. Source: [repositories](../src/main/java/com/postponementsystem/repository/).
* **22 entity classes:** Lecturer, Payment, PaymentAttempt, Postponement, PostponementDocument, PostponementHistory, ProgrammeApplication, Refund, StripeWebhookEvent, Student, UserAccount, UserRole, AcademicOffering, AcademicProgramme, AcademicRegistration, AcademicSemester, AcademicYear, ModuleCatalogue, PostponementAcademicLink, ProgrammeEnrollment, ProgrammeModule and ProgrammeYear. Relationship examples: application → student/lecturer, programme parent → child applications, registration → enrolment/offering by IDs, payment → attempts/refunds by IDs, and application → registration link. See [Postponement](../src/main/java/com/postponementsystem/domain/Postponement.java), [ProgrammeApplication](../src/main/java/com/postponementsystem/domain/ProgrammeApplication.java), [academic entities](../src/main/java/com/postponementsystem/domain/academic/) and DDL below. JPA mappings do not themselves prove every database foreign key exists.
* **View/client surface:** 60 JSP files and two JavaScript files under [webapp](../src/main/webapp/); the audited state-changing paths are the submission forms, student applications, lecturer decision, admin management/payment and registration views, plus [postponement-api.js](../src/main/webapp/resources/js/postponement-api.js). Hiding a control is not authorization.
* **Database sources:** current fresh setups [MySQL](../DatabaseSetup-postponement_system_v2.sql) and [PostgreSQL](../DatabaseSetup-postgresql.sql); destructive development resets [MySQL](../seed-data/Postponement-MySQL-MTU-Reset.sql) and [PostgreSQL](../seed-data/Postponement-PostgreSQL-MTU-Reset.sql); six dated migrations per dialect for payment, notification, normalized schema, data migration, integrity keys and legacy retirement under [mysql migrations](../database/migrations/mysql/) and [postgresql migrations](../database/migrations/postgresql/). Older root SQL files and backups exist; their presence does not establish a deployed schema. [test-schema.sql](../src/test/resources/test-schema.sql) is HSQL test setup, not production DDL.
* **Tests:** 50 Java source files across [tests](../src/test/java/com/postponementsystem/), including test helpers and UI runners. [07](07-test-coverage-analysis.md) maps relevant actual assertions and environments; existence of a class or test name alone is not proof of coverage.

Source inventory and focused workflow traces do not establish all runtime paths, external-system behavior or institutional requirements. Such gaps are identified as unverified/clarification rather than assumed away.
