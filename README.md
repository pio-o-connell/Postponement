# Postponement System

A server-rendered Java/Spring MVC application for managing academic postponement requests. Authorised users can submit postponements for individual modules or complete programmes, and review, approve, or reject them.

The application also manages supporting data for students, lecturers, programmes, modules, semesters, and registrations.

> **Payment integration status:** The payment changes are preliminary. Checkout and refund idempotency, payment gating across all paths, and live Stripe and database workflows are not adequately verified. Do not use this implementation for real payments. The historical deployment and load-test results below predate these changes.

## Contents

- [Postponement System](#postponement-system)
  - [Contents](#contents)
  - [JPA/Hibernate persistence, REST API and real-time notifications](#jpahibernate-persistence-rest-api-and-real-time-notifications)
    - [Concurrent access](#concurrent-access)
      - [Local 100-user HTTP baseline](#local-100-user-http-baseline)
  - [Screenshots](#screenshots)
    - [Desktop](#desktop)
      - [Guest Home and Download Option](#guest-home-and-download-option)
    - [Mobile 320px](#mobile-320px)
      - [Guest Home nd Download Option](#guest-home-nd-download-option)
    - [Student Screenshots](#student-screenshots)
    - [Student Login](#student-login)
      - [Student Home](#student-home)
      - [Submit Postponement](#submit-postponement)
      - [My Applications](#my-applications)
      - [My Profile](#my-profile)
    - [Lecturer Screenshots](#lecturer-screenshots)
      - [Lecturer Login](#lecturer-login)
      - [Lecturer Home](#lecturer-home)
      - [Lecturer Application Decisions](#lecturer-application-decisions)
      - [Lecturer Processed Applications](#lecturer-processed-applications)
      - [Lecturer Profile](#lecturer-profile)
    - [Administrator Screenshots](#administrator-screenshots)
      - [Administrator Login](#administrator-login)
      - [Administrator Dashboard](#administrator-dashboard)
      - [Admin Postponements](#admin-postponements)
      - [Admin Students](#admin-students)
      - [Admin Lecturers](#admin-lecturers)
      - [Admin Modules](#admin-modules)
      - [Admin Programmes](#admin-programmes)
      - [Admin Users](#admin-users)
      - [Admin Assignments](#admin-assignments)
  - [**Frontend Design and Visual Identity**](#frontend-design-and-visual-identity)
    - [Colour scheme](#colour-scheme)
    - [General interface palette](#general-interface-palette)
    - [Typography](#typography)
    - [**Responsive Design**](#responsive-design)
  - [1. Project Overview](#1-project-overview)
    - [Migration and compatibility](#migration-and-compatibility)
  - [Quality Enhancement Programme](#quality-enhancement-programme)
  - [2. Features](#2-features)
    - [Implemented](#implemented)
    - [Outstanding or limited](#outstanding-or-limited)
  - [3. Architecture](#3-architecture)
  - [4. Spring Root/Child Contexts](#4-spring-rootchild-contexts)
    - [Root `WebApplicationContext`](#root-webapplicationcontext)
    - [Why Spring Security remains in the Root context](#why-spring-security-remains-in-the-root-context)
    - [MVC child `WebApplicationContext`](#mvc-child-webapplicationcontext)
    - [Dependency-injection lifecycle](#dependency-injection-lifecycle)
  - [5. Configuration Responsibilities](#5-configuration-responsibilities)
  - [6. Package Structure](#6-package-structure)
  - [7. Business Workflows](#7-business-workflows)
    - [Module postponement submission](#module-postponement-submission)
    - [Programme postponement submission](#programme-postponement-submission)
    - [Approval and rejection](#approval-and-rejection)
    - [Role walkthroughs](#role-walkthroughs)
  - [Web Application Workflows](#web-application-workflows)
  - [Application State Matrix](#application-state-matrix)
  - [06 — Concurrency and Transaction Analysis](#concurrency-and-transaction-analysis)
  - [State Management, Gap Analysis and Verification](#state-management-gap-analysis-and-verification)
    - [Verification and defect-resolution workflow](#verification-and-defect-resolution-workflow)
  - [8. Transaction Management](#8-transaction-management)
    - [Propagation used by postponement repositories](#propagation-used-by-postponement-repositories)
    - [Transaction lifecycle](#transaction-lifecycle)
    - [Administrator operations: intended transaction policy](#administrator-operations-intended-transaction-policy)
  - [9. Transaction Guarantees](#9-transaction-guarantees)
    - [Database transaction guarantees](#database-transaction-guarantees)
    - [Business-process limitations](#business-process-limitations)
  - [10. Filesystem and Email Operations](#10-filesystem-and-email-operations)
    - [Supporting PDF storage](#supporting-pdf-storage)
    - [Email notification](#email-notification)
    - [Outstanding improvements](#outstanding-improvements)
  - [11. Transaction Test Matrix](#11-transaction-test-matrix)
    - [Outstanding test coverage](#outstanding-test-coverage)
    - [Original acceptance-case reference](#original-acceptance-case-reference)
  - [12. Failure Handling](#12-failure-handling)
  - [13. Implemented vs Outstanding Functionality](#13-implemented-vs-outstanding-functionality)
  - [14. Database](#14-database)
    - [Postponement status](#postponement-status)
  - [Database Installation and Default Test Accounts](#database-installation-and-default-test-accounts)
    - [MySQL setup](#mysql-setup)
    - [PostgreSQL setup](#postgresql)
    - [Payment schema for existing databases](#payment-schema-for-existing-databases)
    - [Previous database installation (spring\_project, fallback)](#previous-database-installation-spring_project-fallback)
    - [Database structure](#database-structure)
    - [Default academic data](#default-academic-data)
    - [Default login accounts](#default-login-accounts)
    - [Default test application](#default-test-application)
  - [15. Technologies](#15-technologies)
  - [16. Configuration](#16-configuration)
    - [Local environment variables](#local-environment-variables)
    - [Stripe configuration](#stripe-configuration)
    - [Heroku Google Drive storage](#heroku-google-drive-storage)
    - [SMTP](#smtp)
  - [17. Building and Running](#17-building-and-running)
  - [18. Testing](#18-testing)
    - [Maven package](#maven-package)
    - [Repository (JPA) integration tests](#repository-jpa-integration-tests)
    - [REST API tests](#rest-api-tests)
    - [Transaction integration tests](#transaction-integration-tests)
    - [Authentication, authorization, and mail tests](#authentication-authorization-and-mail-tests)
    - [Static configuration test](#static-configuration-test)
    - [Spring application-context diagnostic](#spring-application-context-diagnostic)
    - [Combined configuration checker](#combined-configuration-checker)
    - [Selenium UI tests](#selenium-ui-tests)
    - [GitHub Actions](#github-actions)
    - [Logging](#logging)
  - [19. Security](#19-security)
    - [Authentication and authorisation](#authentication-and-authorisation)
    - [Security limitations and outstanding work](#security-limitations-and-outstanding-work)
  - [20. Not Implemented / Out of Scope](#20-not-implemented--out-of-scope)
  - [REST API Reference](#rest-api-reference)
  - [21. Known Limitations](#21-known-limitations)
  - [22. Project Structure](#22-project-structure)
  - [23. Author](#23-author)
  - [Repository](#repository)

---

## JPA/Hibernate persistence, REST API and real-time notifications

This document describes the **current Postponement application**, including the verified Heroku deployment. It distinguishes implemented behaviour from tested behaviour, outstanding work, and explicitly excluded functionality; deployment does not mean every external integration or workflow has been independently verified. See [Business Workflows](#7-business-workflows), [Transaction Test Matrix](#11-transaction-test-matrix), and [Security](#19-security) for important limitations.

The application has completed its Java 25/Jakarta migration and is deployed to Heroku. The project owner has verified the deployment.

Persistence now uses Jakarta Persistence with Hibernate (`EntityManager`, `JpaTransactionManager`, XML-configured `LocalContainerEntityManagerFactoryBean`) instead of Spring JDBC for application data. The domain classes are entities; Hibernate does not generate or alter their schema. The `*JpaRepository` classes in `com.postponementsystem.repository` implement DAO interfaces, and services include the preliminary payment integration. The Hibernate dialect is chosen from the JDBC URL (MySQL locally, PostgreSQL when `DATABASE_URL` is set). Spring Security continues to use JDBC authentication.

MySQL URLs use Hibernate's community legacy dialect configured for MySQL 5.7 because the local server is 5.7 and JDBC metadata lookup is disabled. This emits compatible pessimistic row-lock SQL instead of MySQL 8's `FOR UPDATE OF` syntax. It also uses conservative 5.7 SQL for newer MySQL servers; those workflows and live MySQL payment concurrency have not been verified by this change. PostgreSQL dialect selection is unchanged.

A JSON REST API under `/api/**` reuses the same services (and their authorisation checks): `/api/postponements`, `/api/programme-applications`, `/api/students`, `/api/lecturers`, `/api/modules`, `/api/programmes`. It shares the form-login session, requires the CSRF token on changes, returns `401` (not a redirect) when unauthenticated, and returns errors as `{timestamp,status,error,message,path,fieldErrors}`. The lecturer pending list and the student applications page use `resources/js/postponement-api.js` (Fetch API) for in-place details, quick approve/reject and status refresh; the pages work unchanged without JavaScript.

Authenticated browser notifications are delivered by Server-Sent Events at `/notifications/stream`. The existing JavaScript uses `EventSource` to listen for submitted, status-changed, withdrawn, reassigned, archived, and restored application events. Notifications are queued by `@TransactionalEventListener(AFTER_COMMIT)`, so delivery is attempted only after the database transaction commits successfully. The bounded in-memory delivery queue can drop events under load; a warning is logged. The SSE registry is transient and connection-specific: each connection is associated with the authenticated username and roles, and the server removes disconnected emitters. Student status pages refresh in place, while lecturer pending pages reload when an application list changes.

### Concurrent access

Student and administrative submission checks lock the student's database row for the duration of the transaction, serializing these concurrent submissions for that student. Pending duplicate checks use database identifier comparisons, including when a module is identified by CRN. A pending programme application and a pending module application for that programme now block each other in either order. PostgreSQL also has a separately installed guard for direct writes; MySQL and databases without the guard do not have this protection. Decision updates check both the pending state and the assigned lecturer atomically. Postponements have a JPA version column; version-checked administrative corrections and reassignments reject conflicting changes. Existing conditional bulk updates increment the version as well.

**Existing databases:** back up and apply [`add-postponement-version.sql`](./add-postponement-version.sql) once before deploying this version. The application does not apply schema changes automatically. The new column is already included in the fresh database setup scripts. Do not apply the migration to a database that already contains the column. Coordinate application instances during deployment: older instances and direct SQL writes do not increment the version.

The application data source uses HikariCP. Defaults are **provisional**: `DB_POOL_MAXIMUM_SIZE=5`, `DB_POOL_MINIMUM_IDLE=0`, `DB_POOL_CONNECTION_TIMEOUT_MS=30000`, and `DB_POOL_MAX_LIFETIME_MS=1800000`. The local load test below provides an initial baseline, not production sizing. Set these externally after measuring the deployed workload and accounting for all instances and other clients against the Neon/PostgreSQL connection limit. HSQLDB tests do not establish PostgreSQL concurrency behavior.

Tests: `mvn test` runs the repository, mapping/rollback (`JpaMappingTest`), REST and security (`RestApiTest`) tests on HSQLDB. The Selenium browser tests, including `AsyncApiUiTest`, run only with the `ui-tests` profile. The PostgreSQL load test is separately opt-in.

In the isolated browser test, a committed lecturer decision sent a notification to two sessions belonging to the intended student, not to another student. The test triggers the decision through an authenticated browser REST request rather than the quick-action button. Quick-action browser tests remain intermittent, with some WebDriver input events not observed; Tomcat also logs asynchronous mapping errors during SSE shutdown. These issues need investigation before claiming full browser validation.

Test compilation may warn that `PostponementControllerTest` uses deprecated APIs. This warning alone does not indicate a test failure or loss of functionality; updating those APIs is deferred.

#### Local 100-user HTTP baseline

On 25 December 2026, an isolated local Tomcat 11/JVM and PostgreSQL 18.1 instance handled 100 distinct authenticated synthetic sessions: 70 students, 20 lecturers and 10 administrators. The workload used concurrent REST requests, not browsers. It ramped through 10, 50 and 100 users, followed by a 10-second read phase and a simultaneous burst containing 70 student reads, 20 lecturer decisions and 10 administrative submissions. SMTP was disabled and the webapp copy excluded existing uploads.

| Phase | Requests | Duration | p50 | p95 | Unexpected errors |
|---|---:|---:|---:|---:|---:|
| 10-user reads (cold) | 30 | 1.82 s | 31 ms | 1,735 ms | 0 |
| 50-user reads | 150 | 0.44 s | 101 ms | 269 ms | 0 |
| 100-user reads | 300 | 0.70 s | 150 ms | 443 ms | 0 |
| 100-user reads, 10 seconds | 5,519 | 10.11 s | 141 ms | 466 ms | 0 |
| 100-user mixed burst | 100 | 2.10 s | 86 ms | 2,041 ms | 0 |

Two concurrent decisions produced one `200` and one `409`; two duplicate submissions produced one `201` and one `400`. Student responses were checked for other students' records, two forbidden requests returned `403`, and the final record counts were checked. The pool had a maximum of five connections, reached five active connections and had up to 94 threads waiting in sampled observations; no connection timeout occurred in this short run. The reported JVM heap usage after the workload was 375 MiB and includes the in-process load generator.

This is a short, local baseline, not proof of acceptable production performance. It does not measure individual database query times, CPU, long-duration behavior, network/Neon latency, real browser interaction or concurrent SSE connections; browser notification verification remains outstanding. The pool queue and mixed-burst p95 warrant further investigation before choosing production settings.

To repeat, use **only a disposable local** `127.0.0.1/postponement_test` PostgreSQL database initialized with `DatabaseSetup-postgresql.sql`, which includes the duplicate guard. Set `POSTPONEMENT_POSTGRES_LOAD_URL` to its authenticated PostgreSQL URL and run `mvn "-Dtest=PostgresqlHttpLoadTest,AutonomousUiTestEnvironmentTest" test`. The test commits uniquely named synthetic records and removes them afterward; an interruption or cleanup failure can leave records and sequences advance. Never use a production or shared database.

## Screenshots

<img src="assets/images/Home-screen.jpg" alt="Postponement 2026 home screen" width="80%">


### Desktop

<details>
  <summary><strong>View Desktop Screenshots</strong></summary>

#### Guest Home and Download Option

<details>
  <summary>Home and Download</summary>

  <img src="assets/images/Home-screen.jpg" alt="Postponement 2026 home screen" width="40%">


</details>



</details>


### Mobile 320px

<details>
  <summary><strong>View Mobile 320px Screenshots</strong></summary>

#### Guest Home nd Download Option

<details>
  <summary>Home and Download </summary>

  <img src="assets/images/320px-home-screen.jpg" alt="Postponement home screen" width="40%">


</details>

</details>


---

### Student Screenshots

<details> 
  <summary><strong>View Student Screenshots</strong>
  </summary>

### Student Login 
<details>   
  <summary>Home Screen</summary>
&#x20; <img src="assets/images/student/login.jpg" alt="Student home screen" width="60%">

</details>

#### Student Home

<details>   
  <summary>Home Screen</summary>
&#x20; <img src="assets/images/student/student-home.jpg" alt="Student home screen" width="60%">

</details>

#### Submit Postponement

<details>
&#x20; <summary>Postponement Submission</summary>

&#x20; <img src="assets/images/student/student-submit-postponement.jpg" alt="Student postponement submission" width="60%">

</details>

#### My Applications

<details>
&#x20; <summary>My Postponement Applications</summary>

&#x20; <img src="assets/images/student/student-postponement-applications.jpg" alt="Student applications" width="60%">

</details>

#### My Profile
<details>
&#x20; <summary>My Profile</summary>

&#x20; <img src="assets/images/student/student-my-profile.jpg" alt="Student applications" width="60%">

</details>

</details>

---

### Lecturer Screenshots

<details>
&#x20; <summary><strong>View Lecturer Screenshots</strong></summary>

#### Lecturer Login

<details>
&#x20; <summary>Dashboard</summary>

&#x20; <img src="assets/images/lecturer/lecturer-login.jpg" alt="Lecturer login" width="60%">

</details>

#### Lecturer Home

<details>
&#x20; <summary>Home</summary>

&#x20; <img src="assets/images/lecturer/lecturer-home.jpg" alt="Lecturer home" width="60%">

</details>

#### Lecturer Application Decisions

<details>
&#x20; <summary>Review and Decide Applications</summary>

&#x20; <img src="assets/images/lecturer/lecturer-pending-applications.gif" alt="Lecturer application decisions" width="60%">

</details>

#### Lecturer Processed Applications 

<details>
&#x20; <summary>Processed Applications </summary>

&#x20; <img src="assets/images/lecturer/lecturer-proecessed-applications.jpg" alt="Lecturer processed applications" width="60%">

</details>

#### Lecturer Profile 

<details>
&#x20; <summary>Lecturer Profile  </summary>

&#x20; <img src="assets/images/lecturer/lecturer-profile.jpg" alt="Lecturer processed applications" width="60%">

</details>



</details>

---

### Administrator Screenshots

<details>
&#x20; <summary><strong>View Administrator Screenshots</strong></summary>

#### Administrator Login

<details>
&#x20; <summary>Login</summary>

&#x20; <img src="assets/images/admin/admin-login.jpg" alt="Administrator login" width="60%">

</details>

#### Administrator Dashboard

<details>
&#x20; <summary>Dashboard</summary>

&#x20; <img src="assets/images/admin/admin-home.jpg" alt="Administrator dashboard" width="60%">

</details>

#### Admin Postponements

<details>
&#x20; <summary>Admin Postponements</summary>

&#x20; <img src="assets/images/admin/admin-postponements.jpg" alt="Admin Postponements
 screens" width="60%">

</details>

#### Admin Students

<details>
&#x20;<summary>Admin Students</summary>

&#x20; <img src="assets/images/admin/admin-students.jpg" alt="Admin Students" width="60%">

</details>

#### Admin Lecturers

<details>
&#x20;<summary>Admin Lecturers</summary>

&#x20; <img src="assets/images/admin/admin-lecturers.jpg" alt="Admin Lecturers" width="60%">

</details>

#### Admin Modules

<details>
&#x20;<summary>Admin Modules</summary>

&#x20; <img src="assets/images/admin/admin-modules.jpg" alt="Admin Modules" width="60%">

</details>

#### Admin Programmes

<details>
&#x20;<summary>Admin Programmes</summary>

&#x20; <img src="assets/images/admin/admin-programme.jpg" alt="Admin Programmes" width="60%">

</details>

#### Admin Users

<details>
&#x20;<summary>Admin Users</summary>

&#x20; <img src="assets/images/admin/admin-users.jpg" alt="Admin Users" width="60%">

</details>

#### Admin Assignments

<details>
&#x20;<summary>Admin Assignments</summary>

&#x20; <img src="assets/images/admin/admin-assignments.jpg" alt="Admin Assignments" width="60%">

</details>

</details>

---

## **Frontend Design and Visual Identity**

The browser tab uses the application's [favicon](src/main/webapp/resources/images/favicon-2.jpg).

### Colour scheme

There are already many colours in a garden, so the application uses a restrained palette: a primary colour for text and headings, a secondary colour for calls to action (CTAs), and whitespace where appropriate.

The main page uses the **rule of thirds** to create a balanced and visually interesting composition.

[Image Color Picker](https://imagecolorpicker.com/) was used to help select the colour palette.

The resulting colour palette is shown below.

<div style="margin-left: 40px;">
  <img src="./assets/images/palette.png" alt="Colour palette swatch" style="width:60%;">
</div>
<details>
<summary>Colour palette details</summary>

| Colour | Hex | Usage |
|---|---|---|
| Dark Forest Green | `#3B4D32` | Primary green / headings |
| Deep Green | `#2A5B44` | CTA / secondary colour |
| Off-White | `#F5F5F0` | Main background |
| Charcoal Blue-Grey | `#303B41` | Primary text |
| Muted Grey | `#878679` | Secondary text / subtle details |
| Dark Olive | `#444235` | Dark accents |
| Sage Grey | `#B3B8AB` | Borders and background areas |
| Muted Blue-Grey | `#738B8F` | Highlight links and hover effects |
| Deep Teal Green | `#33524E` | Supporting accents |

</details>

CSS custom properties use descriptive names:

```css
:root {
    --forest-green: #3b4d32;
    --deep-green: #2a5b44;
    --off-white: #f5f5f0;
    --charcoal-blue-grey: #303b41;
    --muted-grey: #878679;
    --dark-olive: #444235;
    --sage-grey: #b3b8ab;
    --muted-blue-grey: #738b8f;
    --deep-teal-green: #33524e;
}
```

The palette above documents the original design reference. The current stylesheets also use adjusted shades for individual components and authenticated pages.


### General interface palette

| Interface element | Design reference |
|---|---|
| Main background | Off-white |
| Primary headings | Dark forest green |
| Primary text | Charcoal blue-grey |
| CTA buttons | Deep green |
| Borders and separators | Sage grey |
| Secondary text | Muted grey |
| Supporting accents | Deep teal green |


### Typography

Postponement uses two sans-serif font families to provide a clear visual hierarchy.

- **Primary — Roboto:** body text, forms, flight results, passenger details, seat labels and booking information.
- **Secondary — Montserrat:** page headings, section titles and selected navigation headings.

Both fonts use sensible fallback fonts.

```css
:root {
    --font-primary: "Roboto", "Segoe UI", Arial, sans-serif;
    --font-secondary: "Montserrat", "Roboto", "Segoe UI", Arial, sans-serif;
}
```

The colour palette and typography are intended to create a clear, accessible and consistent interface without unnecessarily changing the original application's layout and structure.


### **Responsive Design**

The interface adapts to smaller screens using CSS media queries.

The principal responsive breakpoint is `700px`.

On smaller screens:

* Page margins and content padding are reduced.  
* Navigation spacing is adjusted.  
* The account bar adapts to the available width.  
* Forms and authentication panels remain within the viewport.  
* Tables can scroll horizontally within their available space.  
* Modal dialogs and detail layouts adapt to narrower screens.

The responsive design retains the shared application layout while making the interface usable on desktop, tablet and mobile devices.

---

## 1. Project Overview

The application provides:

- JDBC-backed Spring Security form login
- JPA/Hibernate persistence behind the existing DAO interfaces
- A JSON REST API (`/api/**`) alongside the JSP pages
- Module postponement submission
- Programme postponement submission
- PDF supporting-document upload
- Postponement listing and filtering
- Approval and rejection of pending postponements
- Student, lecturer, module, and programme administration
- Admissions email notifications
- JSP views composed with a shared layout

The application uses Java 25, Spring MVC 7, JPA with Hibernate ORM 7.3, Jakarta JSP and embedded Tomcat 11. Apache Tiles has been replaced by Spring view definitions and a shared JSP layout. It is not a Spring Boot, SPA, or microservices application; the JSP frontend is retained and the REST API complements it.

The Java/Jakarta migration is complete, and the Heroku deployment has been verified by the project owner. An earlier Maven package and runtime context diagnostic passed; see the testing section and State Matrix for the scope of later checks. Not all application workflows or external integrations have been independently verified. The application's local development port 3307 is served by MySQL 5.7; a separate MySQL 8.4 server is also installed. Selected isolated MySQL 8.4 tests passed only after allowing a deprecated legacy foreign key during schema creation.

### Migration and compatibility

This table compares the original Maven baseline with the current migration. The change is intended to retain the existing Spring MVC/JDBC/Security, XML configuration, JSP and Maven WAR architecture while replacing APIs and libraries that are incompatible with Java 25, Jakarta EE and Tomcat 11.

| Component | Original version or arrangement | Current version or arrangement | Status |
|---|---|---|---|
| Java compiler target | Java 8 | Java 25 | Changed |
| Spring Framework | 4.0.0.RELEASE | 7.1.0 | Changed |
| Spring Security | 3.2.5.RELEASE | 7.2.0 | Changed |
| Application architecture | Spring MVC, Spring JDBC, Spring transactions, XML configuration, JSP, Maven WAR | Spring MVC, JPA/Hibernate, Spring transactions, XML configuration, JSP, Maven WAR, REST API | Persistence changed from JDBC to JPA; layering unchanged |
| Hibernate ORM | Not used | 7.3.13.Final | Added |
| Jackson (JSON for REST) | Not used | 3.3.1 (`tools.jackson`) | Added |
| Servlet API | Java EE `javax.servlet` 3.1.0 | Jakarta Servlet 6.1.0 | Changed |
| JSP tag library | JSTL 1.2 | Jakarta Tags API 3.0.2 and implementation 3.0.1 | Changed |
| Page layouts | Apache Tiles 3.0.1 | Spring view definitions and shared JSP layout | Replaced |
| Multipart uploads | Commons FileUpload 1.3.1 resolver | Servlet multipart support via `StandardServletMultipartResolver` | Replaced |
| Mail | JavaMail 1.4.7 (`javax.mail`) | Jakarta Mail 2.0.5 | Changed |
| Validation API | `javax.validation` 1.1.0.Final | Jakarta Validation 3.1.1 | Changed |
| Hibernate Validator | 5.0.1.Final | 9.2.0.Final | Changed |
| Embedded Tomcat | 8.5.23 | 11.0.29 | Changed |
| MySQL Connector/J | 5.1.6 | 9.7.0 | Changed |
| PostgreSQL JDBC | 9.4.1212 | 42.7.15 | Changed; Heroku deployment verified, full PostgreSQL compatibility not independently verified |
| HSQLDB test database | 2.0.0 | 2.7.4 | Changed |
| DBUnit | 2.4.9 | 3.5.3 | Changed |
| Spring Test DBUnit | 1.1.0 | 1.1.0 | Unchanged |
| JUnit | 4.11 | 4.13.2 | Changed |
| Selenium | 4.13.0 | 4.54.0 | Changed |
| Logging | SLF4J 1.5.8 with Log4j 1.2.12 | SLF4J 2.0.17 with Logback 1.5.38 | Replaced |
| Maven packaging | WAR | WAR | Unchanged |

Maven 3.9.12 is the installed build tool and is not pinned as a Maven Wrapper version in the project. The application's existing MySQL server on port 3307 remains MySQL 5.7; MySQL 8.4 checks used an isolated test instance. Its default foreign-key rule exposes a legacy schema compatibility issue, documented under [Testing](#18-testing); the application schema has not been redesigned as part of this migration.

---

## Quality Enhancement Programme

The application is structured around the four objectives in the [Application Quality, Security, Transaction Integrity and Testing Enhancement Specification](<implementations/Postponement – Application Quality, Security, Transaction Integrity and Testing Enhancement Specification.md>). It retains the existing Java/Spring MVC architecture and improves selected areas incrementally.

### Local GUI enhancements

- Flash notifications are rendered by the shared [layout JSP](src/main/webapp/WEB-INF/jsp/templating/layout.jsp) and [notification fragment](src/main/webapp/WEB-INF/jsp/templating/flash.jsp). Controllers may set `flashType` to `success`, `error`, `warning`, or `info`; notification text is escaped by JSTL and the close control is handled by the existing dependency-free JavaScript.
- Administrator user account management uses fixed 10-record server-side pagination and username search. The controller accepts `page` and `search` parameters, and the JPA repository applies `setFirstResult`/`setMaxResults` plus a matching count query.
- Server-side pagination also covers administrator postponement, student, lecturer, module, and programme listings; lecturer pending, processed, and programme-oversight applications; and each student's module and programme applications. Queries apply the current archive, ownership, lecturer-assignment, or coordinator filters before paging, with matching count queries and stable sort orders.
- Pagination is exposed through a shared JSTL fragment with only Previous/Next arrow controls and visible record ranges. The controls are hidden for single-page results; otherwise, arrows are visible and disabled at the first, last, and empty-results boundaries. Navigation preserves active query parameters without new frontend dependencies.

| Objective | Current status |
|---|---|
| Security | JDBC authentication, BCrypt migration, role-aware dashboards, URL authorisation, CSRF protection, student ownership checks, and assigned-lecturer decision enforcement are implemented. Broad CRUD and all-role browser coverage remains incomplete. |
| Transactions | Selected postponement submission and decision workflows use Spring transaction boundaries and conditional updates. HSQLDB and isolated MySQL tests provide selected evidence; MySQL concurrency and every administrator CRUD workflow are not fully verified. |
| Notifications | JavaMail configuration is externalised and notification failure is kept separate from a committed postponement. Unit tests use a recording sender. Live SMTP delivery and durable retries are not implemented or verified. |
| Testing | Maven unit, DAO, transaction, security, mail, context-diagnostic, and Selenium test infrastructure is present. Test scope and environment limits are recorded in the [Transaction Test Matrix](#11-transaction-test-matrix) and [Testing](#18-testing) sections. |

The specification is a design and verification target, not evidence that every proposed scenario has passed. Features that are not implemented or not proven are identified explicitly throughout this document.

---

<a id="features"></a>

## 2. Features

### Implemented

- Form-based authentication through the `users` and `user_roles` tables
- Student and module selection for module postponements
- Student and programme selection for programme postponements
- Supporting PDF upload
- Download of an uploaded postponement form by ID
- Admission notification email initiation
- Postponement filtering by student, module, programme, or coordinator
- Conditional approval/rejection decision updates
- Decision lecturer and required rejection reason for ordinary rejections
- Rollback cleanup for newly written supporting documents
- CRUD workflows for students, lecturers, modules, and programmes
- Shared JSP layout through Spring view definitions
- Embedded Tomcat launch support
- HSQLDB-based DAO and transaction integration testing
- Selenium browser-test classes
- Spring Root/child context diagnostics
- Role-aware login routing and student, lecturer, and administrator dashboards
- Server-side role restrictions, student ownership checks, and coordinator-scoped lecturer decisions
- CSRF protection and POST-only state-changing routes
- External SMTP configuration with a test-recipient override
- BCrypt migration for legacy plaintext passwords after successful authentication
- PDF size/signature checks and protected document storage/downloads
- Authenticated Server-Sent Events at `/notifications/stream`
- After-commit real-time notifications for submissions, decisions, withdrawals, reassignments, corrections, archive, and restore operations
- Browser status refresh and notification messages through the existing dependency-free JavaScript

### Outstanding or limited

- Crash-safe coordination of PDF files and database commits
- Durable email retries
- Live SMTP delivery verification
- Comprehensive MySQL concurrency verification
- A comprehensive audit history beyond the recorded application events
- A document-reference database table
- Notification history and durable missed-update replay
- A persistent notification outbox for multi-instance deployments
- Comprehensive CRUD and all-role authentication regression coverage

---

<a id="architecture"></a>

## 3. Architecture

The application uses two Spring `WebApplicationContext` instances. These diagrams describe the current source, not a separately deployed payment service. See the [architecture verification report](#architecture-verification-report) for evidence and limitations.

![Simplified architecture, light theme](./assets/images/architecture/architecture-simple-light.png#gh-light-mode-only)
![Simplified architecture, dark theme](./assets/images/architecture/architecture-simple-dark.png#gh-dark-mode-only)

![Simplified Spring contexts and beans](./assets/images/architecture/contexts-simple.png)

The [editable diagram source](./assets/images/architecture/render-current-diagrams.ps1) uses Windows `System.Drawing`. Run it with `-Simple` to generate the simplified diagrams; without that switch it generates the earlier detailed versions. The [component relationship diagrams](./.github/modernize/assessment/engines/facts/architecture-diagram.md) provide a text-editable view.

### Earlier generated diagrams

These are the previous, more detailed generated versions, retained unchanged.

![Earlier generated architecture, light theme](./assets/images/architecture/architecture-current-light.png)
![Earlier generated architecture, dark theme](./assets/images/architecture/architecture-current-dark.png)
![Earlier generated Spring contexts and beans](./assets/images/architecture/contexts-current.png)

### Original diagrams

These historical diagrams are preserved unchanged and displayed alongside the current diagrams. They predate JPA and payments: the original architecture images name `DataSourceTransactionManager`, and the original context diagram mentions Tiles and independent DAO transactions. Do not use them as a description of the current implementation.

![Original architecture, light theme](./assets/images/architecture/architecture-white.jpeg)
![Original architecture, dark theme](./assets/images/architecture/architecture-dark.jpeg)
![Original Spring contexts and beans](./Architecture-contexts-and-beans.png)

`diagnostic-results.png` is a pre-refactor baseline showing the original context-registration problem, not evidence of the current configuration. See the [context diagnostic](#spring-application-context-diagnostic) for the current checks.

The MVC flow resolves a returned `ModelAndView` through Spring view beans and renders it using the shared JSP layout.

<a id="architecture-verification-report"></a>

### Architecture verification report

This is a source review of the current working tree, not proof that the payment changes have run successfully. The original diagrams are retained above; their transaction manager, Tiles and DAO propagation labels describe an older design.

#### Payment workflow

The following illustrates the implemented confirmation path, **not** a guarantee that every administrative or legacy path enforces the gate:

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    Student["Student"] --> Submit["Application submission"]
    Submit -->|"creates obligation"| Pending["Pending payment"]
    Pending -->|"starts checkout"| Checkout["Stripe Checkout"]
    Checkout -->|"browser return with session ID"| Retrieve["Server retrieves Stripe session"]
    Retrieve --> Shared["Session validation and payment success"]
    Shared -->|"matching complete paid attempt"| Paid["Database payment succeeded"]
    Paid -->|"payment gate"| Review["Eligible for lecturer review"]
    Paid -->|"administrator requests"| Refund["Refund pending or processing"]
```

Checkout creation or a browser redirect alone is not confirmation. The server retrieves the Checkout Session and checks its identity, attempt, owner, application, fee, EUR currency, complete and paid statuses, and PaymentIntent. This direct return-and-verify flow is used locally and on Heroku. Abandoned sessions are not assumed to be cancelled or unpaid. The [payment service](./src/main/java/com/postponementsystem/service/PaymentServiceImpl.java), [gateway](./src/main/java/com/postponementsystem/service/StripeGatewayImpl.java), and [web controller](./src/main/java/com/postponementsystem/controllers/PaymentController.java) implement the active path. The [webhook controller](./src/main/java/com/postponementsystem/controllers/StripeWebhookController.java) and processing code are retained but disabled.

Source entry points: [checkout orchestration, return verification and refund initiation](./src/main/java/com/postponementsystem/service/PaymentServiceImpl.java), [payment persistence](./src/main/java/com/postponementsystem/repository/PaymentJpaRepository.java), [decision payment check](./src/main/java/com/postponementsystem/service/PostponementServiceImpl.java), and `concurrentDecisionsCannotBothSucceed` in [PostponementTransactionTest](./src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java).

| Area | Source-verified finding and test limits |
|---|---|
| Payment architecture | [`Payment`](./src/main/java/com/postponementsystem/domain/Payment.java), [`PaymentAttempt`](./src/main/java/com/postponementsystem/domain/PaymentAttempt.java), [`Refund`](./src/main/java/com/postponementsystem/domain/Refund.java) and [`StripeWebhookEvent`](./src/main/java/com/postponementsystem/domain/StripeWebhookEvent.java) are persisted through [`PaymentJpaRepository`](./src/main/java/com/postponementsystem/repository/PaymentJpaRepository.java). The programme application and its child module records share a programme-level payment obligation. This is part of the existing application, not a microservice. |
| Spring contexts | [`web.xml`](./src/main/webapp/WEB-INF/web.xml), [`root-context.xml`](./src/main/webapp/WEB-INF/root-context.xml) and [`mvc-dispatcher-servlet.xml`](./src/main/webapp/WEB-INF/mvc-dispatcher-servlet.xml) define Root service/repository scanning and MVC child controller scanning. Root owns `JpaTransactionManager`, the `EntityManagerFactory` and the HikariCP-backed `DataSource`. The historical diagnostic counts do not verify the new payment beans. |
| Payment workflow | [`PaymentServiceImpl`](./src/main/java/com/postponementsystem/service/PaymentServiceImpl.java) creates obligations and reserves checkout attempts; [`PostponementServiceImpl`](./src/main/java/com/postponementsystem/service/PostponementServiceImpl.java) checks successful payment on a decision path. Late payment events no longer reopen decided or withdrawn applications. Checkout eligibility and withdrawal are not atomic, and payment gating across all legacy or administrator paths remains unverified. |
| Stripe and refunds | [`StripeGatewayImpl`](./src/main/java/com/postponementsystem/service/StripeGatewayImpl.java) retrieves sessions; the service checks the session attempt, application, amount, EUR, payment intent and metadata before recording a successful payment. Administrators can manually retrieve and verify refund status from Stripe; submission alone is not confirmation of a completed refund. Webhook processing is disabled in this checkout. Live Stripe verification and broader payment-service authorisation remain outstanding. |
| Database integrity | Both [MySQL](./database/migrations/mysql/V20261226__add_payment_processing.sql) and [PostgreSQL](./database/migrations/postgresql/V20261226__add_payment_processing.sql) migrations define unique application-payment, Stripe identifier, attempt-key and event-ID constraints, and foreign keys from attempts/refunds to payments. The polymorphic application and student identifiers are not backed by application/student foreign keys. These migrations have not been live-tested. |
| Transactions | Root config enables annotation-driven JPA transactions. Checkout attempts and refund reservations commit before their Stripe calls; verified checkout confirmation is persisted transactionally. Administrators can request checks of recorded Checkout sessions and refunds; reconciliation is not automatic. |
| Concurrent testing | [`PaymentProcessingTest`](./src/test/java/com/postponementsystem/service/PaymentProcessingTest.java) exercises concurrent checkout reservations and confirmations on HSQLDB, including direct calls to the dormant webhook processor; [`PostponementTransactionTest`](./src/test/java/com/postponementsystem/repository/PostponementTransactionTest.java) covers competing decisions and late payments. Earlier PostgreSQL and HTTP load observations elsewhere in this README concern the earlier baseline, not this payment implementation. No live Stripe, MySQL or PostgreSQL payment flow has been verified. |
| Diagrams | Simplified matching light/dark diagrams and a context diagram show the current view. The earlier generated diagrams and original images remain unchanged and visible above. |

#### Concurrency mechanisms and gaps

| Mechanism and source | Intended protection | Evidence and limitations |
|---|---|---|
| Student-row locking in selected [`PostponementServiceImpl`](./src/main/java/com/postponementsystem/service/PostponementServiceImpl.java) / [`PostponementJpaRepository`](./src/main/java/com/postponementsystem/repository/PostponementJpaRepository.java) submission paths | Serializes selected concurrent submissions for the same student. | Earlier concurrency tests and load runs are documented below, but do not prove current MySQL, PostgreSQL or payment behavior. Direct writes and paths outside the checks remain a concern. |
| Conditional decision updates and the postponement version column | Rejects selected stale decisions and conflicting administrative updates. | Competing decisions are covered by the HSQLDB test; this is not full database-specific concurrency verification. |
| Payment and attempt row locks in [`PaymentJpaRepository`](./src/main/java/com/postponementsystem/repository/PaymentJpaRepository.java) | Coordinates selected local attempt, payment and refund updates; refund reservation counts outstanding refunds. | Competing checkout reservations were tested on HSQLDB, not MySQL or PostgreSQL. Refund concurrency has not been tested. |
| Unique payment, session, attempt-key, refund and event IDs in the migrations | Rejects duplicate local records when the relevant constraints are installed. | The persisted checkout key and a refund-specific key are sent to Stripe. Distinct partial refund submissions are not deduplicated; constraints do not alone prevent duplicate financial operations. Not verified against live payment databases. |
| Dormant webhook event ID and processed-status check | Intended to reject duplicate event rows and skip an already processed event if webhook processing is reintroduced. | The endpoint is disabled. Concurrent delivery and failure recovery would require further work before re-enabling it. |
| HikariCP and `JpaTransactionManager` in [`root-context.xml`](./src/main/webapp/WEB-INF/root-context.xml) | Pool database connections and provide transaction boundaries around annotated operations. | A pool is not a concurrency correctness mechanism. Reservations survive an interrupted network call, but recovery and reconciliation require further work and live verification. |

---

## 4. Spring Root/Child Contexts

### Root `WebApplicationContext`

Loaded by `ContextLoaderListener` from `root-context.xml` and `spring-security.xml`, the Root context contains:

- `DataSource`
- `LocalContainerEntityManagerFactoryBean` (`entityManagerFactory`) and the Hibernate JPA vendor adapter
- `JpaTransactionManager` (`transactionManager`)
- `TransactionTemplate`
- `RepositoryExceptionTranslationPostProcessor`, which translates JPA/Hibernate failures thrown by `@Repository` classes into Spring `DataAccessException`s (deliberate `IllegalArgumentException`s pass through unchanged)
- JavaMail infrastructure
- The explicitly registered `com.postponementsystem.domain.Mail` bean
- Repository/DAO beans
- Service beans
- Spring Security authentication and filter-chain beans

<a id="component-scanning"></a>

The Root context scans:

- `com.postponementsystem.service`
- `com.postponementsystem.repository`

It does not scan controller packages.

### Why Spring Security remains in the Root context

`DelegatingFilterProxy` resolves `springSecurityFilterChain` in the Root context by default. JDBC authentication also needs the Root context's `dataSource`, so `spring-security.xml` is loaded there.

### MVC child `WebApplicationContext`

The `mvc-dispatcher` `DispatcherServlet` loads `mvc-dispatcher-servlet.xml` and creates the MVC child context. It contains:

- Spring MVC controllers
- MVC annotation handling
- Bean validation
- Spring view definitions and the shared JSP layout
- Multipart upload handling
- Static resource handling

The child context scans only `com.postponementsystem.controllers`.

<a id="parentchild-bean-visibility"></a>

The child may access inherited infrastructure, services and repositories from the parent. The parent cannot access child beans. Controllers therefore inject services from the parent, and services inject repositories from the parent.

Restricting each context's component scan prevents broad scanning from creating duplicate service and repository instances in both contexts. The Root context should not depend on MVC controllers.

An earlier runtime context diagnostic checked ownership, injection and transaction proxies. Its recorded component counts predate the payment components and are not current totals. The XML scan boundaries above are the basis for the current diagram; rerun the diagnostic in a suitably isolated environment to verify current runtime registration.

### Dependency-injection lifecycle

1. The Root context creates the `DataSource` and the `EntityManagerFactory`.
2. The Root context creates repositories, which receive a shared `EntityManager` through `@PersistenceContext`.
3. The Root context creates services and injects their repositories.
4. The `DispatcherServlet` creates the MVC child context and its controllers.
5. Controllers inject services inherited from the Root context.

`@Autowired` supplies Spring-managed dependencies, such as a service's repository or a controller's service. Ordinary method parameters, including request parameters, do not require `@Autowired`.

---

## 5. Configuration Responsibilities

| File | Responsibility |
|---|---|
| `src/main/webapp/WEB-INF/root-context.xml` | Root infrastructure, component scanning, database configuration, JPA entity manager factory, transactions, mail |
| `src/main/webapp/WEB-INF/spring-security.xml` | JDBC authentication, Spring Security filter chains (form login for the JSP application, a stateless-entry-point chain for `/api/**`) |
| `src/main/webapp/WEB-INF/mvc-dispatcher-servlet.xml` | Controllers, MVC validation, view resolution, multipart handling, static resources |
| `src/main/webapp/WEB-INF/web.xml` | Root context listener, DispatcherServlet, Spring Security filter |
| `src/main/resources/repository-context.xml` | Repository test and command-line `App` context |
| `src/main/webapp/WEB-INF/views.xml` | Server-rendered JSP view definitions |

<a id="mvc-annotation-configuration"></a>

`mvc:annotation-driven` explicitly uses the `LocalValidatorFactoryBean` named `validator`.

The MVC child has one annotation-driven declaration; the duplicate plain declaration was removed:

```xml
<mvc:annotation-driven validator="validator"/>
<bean id="validator" class="org.springframework.validation.beanvalidation.LocalValidatorFactoryBean"/>
```

---

<a id="packages"></a>

## 6. Package Structure

| Package | Responsibility |
|---|---|
| `com.postponementsystem.controllers` | Spring MVC controllers and embedded-Tomcat launcher |
| `com.postponementsystem.controllers.rest` | REST controllers (`@RestController`) and the `@RestControllerAdvice` error handler |
| `com.postponementsystem.dto` | JSON request/response records with Jakarta Validation constraints |
| `com.postponementsystem.domain` | Domain classes, which are also the JPA entities (`@Entity`, `@Table`, `@Column`, read-only `@ManyToOne` associations) |
| `com.postponementsystem.repository` | DAO interfaces and `*JpaRepository` implementations (`EntityManager`), `AbstractJpaRepository`, `DatabaseDialects` |
| `com.postponementsystem.persistence` | Repository exception translation |
| `com.postponementsystem.service` | Service interfaces and implementations |
| `com.postponementsystem.exceptions` | Form-upload and postponement-state exceptions |

---

<a id="postponement-flows"></a>

## 7. Business Workflows

### Managing student registrations

Administrators can open a student from the student list and select **Edit Programme / Modules**, or use the **Edit** button on the student list. Personal details and registrations have separate save buttons. The dialog warns before discarding unsaved changes in the other section. Choose an active programme and its active module offerings, then save. At least one module is required because the programme is recorded through module registrations. Replacing existing registrations requires confirmation and leaves earlier postponement applications and their history unchanged.

The student list shows registered programmes, and **View** displays personal details and registrations read-only. When adding a student, the programme and its modules can be selected; if a programme is chosen, at least one module must be selected. A student can also be added without registrations and assigned them later.

### Module postponement submission

<a id="student-submission"></a>

After signing in, a student is directed to `/student/dashboard`. Select **Submit a module postponement** to open `/admin/postponement/addModulePostponementPage1`, relative to the application context.

The current implementation, represented by `PostponementController.displayModulePostponementPage2(...)`, performs these steps:

1. Receive student, module, and CRN information.
2. Resolve the module and validate that it corresponds to the supplied CRN.
3. Resolve the student's registered programme and the programme coordinator.
4. Insert the postponement record and retrieve its generated `Pos_ID`.
5. Write the uploaded PDF using that ID within the service transaction.
6. Create the payment obligation in the same submission transaction.
7. After the transaction commits, initiate an admissions email notification. The review dialog lets the student pay EUR 50 immediately or save the application unpaid and use **Pay Now** later.

The service rolls back the database insert if storing the document fails and registers rollback cleanup for files created by the submission. Local files are not overwritten. Database transactions do not make filesystem or Drive writes atomic: process crashes, unknown outcomes, or cleanup failures can still require manual reconciliation.

### Programme postponement submission

From `/student/dashboard`, select **Submit a programme postponement** to open `/admin/postponement/addProgrammePostponementPage1`.

The current implementation, represented by `PostponementController.displayProgrammePostponementPage2(...)`, performs these steps:

1. Retrieve modules registered to the student and programme.
2. Resolve the programme coordinator.
3. Create one postponement record for each registered module.
4. Retrieve generated postponement IDs.
5. Save a copy of the supporting PDF for each generated ID.
6. Create one payment obligation for the programme group.
7. After the transaction commits, initiate an admissions email notification. The student can pay EUR 100 immediately or save the application unpaid and use **Pay Now** later.

The application and PDF remain saved if Checkout is cancelled or cannot be started. The existing POST checkout path is called after submission commits; no new payment page or webhook is required. Lecturer review and lecturer emails follow verified payment, not submission.

The module form and programme summary show only active module offerings registered to the authenticated student by CRN, not every offering in their programme. The controller calls `submitProgrammePostponement(...)`. Its DAO retrieves all registered modules and inserts each row with a generated ID in one transaction. An empty registration set is rejected. If a file write fails, the transaction rolls back and the service attempts to delete files created by that submission. The separate `createProgrammePostponement(...)` DAO method uses a batch insert and does not return IDs.

An HSQLDB integration test checks successful creation of both records and files; another injects a file collision and verifies database rollback and cleanup without overwriting the existing file. These tests do not establish crash-safe storage or SMTP delivery.

### Approval and rejection

<a id="lecturer-approval"></a>
<a id="lecturer-rejection"></a>
<a id="concurrent-lecturer-decisions"></a>

`PostponementServiceImpl.decidePostponement(...)` implements:

1. Require the authenticated account to match the supplied decision-maker identity.
2. Validate the decision and require a reason for rejection, and retrieve the postponement.
3. Verify that the application is paid, pending and unarchived.
4. Require the assigned lecturer for lecturer decisions; administrators may oversee decisions.
5. Conditionally update the status to `True` or `Rejected`, recording the decision lecturer and any required rejection reason.
6. Require exactly one updated row.

Current statuses are:

| `Approved` value | Meaning |
|---|---|
| `False` | Pending |
| `True` | Approved |
| `Rejected` | Rejected |
| `Withdrawn` | Withdrawn |

The controller obtains the authenticated username. The service requires a lecturer to match the postponement's assigned lecturer; an administrator may decide any pending postponement. Decisions are submitted by POST with CSRF protection; the former state-changing GET routes have been removed.

The conditional SQL update requires the row still to be pending, so a stale decision cannot overwrite a completed one. A concurrent HSQLDB test checks that two competing decisions cannot both succeed; this is not proof of MySQL concurrency behaviour. A missing row is translated into a business exception.

An individual decision updates only the selected postponement; it does not remove programme registrations. Legacy bulk approval DAO methods remain but are not exposed through the decision service or controller.

### Role walkthroughs

**Student:** sign in with a student account whose username matches `Student_ID` → use the student dashboard to submit a module or programme request → check its pending/approved/rejected status under **My applications** → download only documents belonging to that account → log out.

**Lecturer:** sign in with a lecturer account whose username matches `Lect_ID` → use **Pending applications** to review assigned paid requests and supporting documents → approve, or reject with a reason → confirm the processed request in **Processed applications** → log out.

**Administrator:** sign in with an individually provisioned account carrying `ROLE_ADMIN` → use the administrator dashboard to manage accounts, students, lecturers, modules, programmes and postponements → inspect application history where available → log out.

The `postponement_history` table records selected application events; it is not a comprehensive audit of every operation. Document references are stored on postponement records.

## Web Application Workflows

Typical requests follow **browser → Spring MVC controller → service → JPA repository → database**. REST controllers use the same services where routes overlap. Spring Security handles authentication, route authorization and CSRF; services apply additional ownership, assignment and business checks. JSP renders the interface and JavaScript enhances selected pages. Stripe Checkout is external; payment-related lecturer email is separate from after-commit, in-memory SSE notifications.

These diagrams describe source behavior, not proof of end-to-end execution. See the [verification register](./State%20Matrix/09-verification-execution-register.md) for environment-specific results.

### Student module postponement

```mermaid
flowchart TD
    A["Student signs in"] --> B["Select registered module and complete form"]
    B --> C{"Owner, PDF, reason, registration and assignment valid?"}
    C -- No --> X["Reject; no application committed"]
    C -- Yes --> D{"Within limits and no pending conflict?"}
    D -- No --> X
    D -- Yes --> E["Service persists pending application and payment obligation"]
    E --> F{"Pay now?"}
    F -- No --> G["Pending application; unpaid obligation"]
    F -- Yes --> H["Checkout and verified return"]
    H --> I["Paid pending application eligible for ordinary review"]
    H -- "Cancel, failure or uncertainty" --> J["Application remains saved; inspect payment before retry"]
```

### Student programme postponement

```mermaid
flowchart TD
    A["Student signs in and selects registered programme"] --> B{"Reason, PDF, registrations and assignments valid; no conflict?"}
    B -- No --> X["Reject; no partial application committed"]
    B -- Yes --> C["Persist programme parent and pending module children"]
    C --> D["Create one programme payment obligation"]
    D --> E{"Pay now?"}
    E -- No --> F["Children pending; obligation unpaid"]
    E -- Yes --> G["Checkout and verified return"]
    G --> H["Paid children become eligible for individual decisions"]
    G -- "Cancel or uncertain" --> J["Children remain pending; inspect payment before retry"]
    H --> I["Parent status is derived from child decisions"]
```

### Stripe Checkout and payment confirmation

```mermaid
flowchart TD
    A["Student initiates payment"] --> B["Reserve or retrieve payment attempt"]
    B --> C{"Existing Checkout session?"}
    C -- "Open" --> D["Reuse session and redirect to Stripe"]
    C -- "Expired and unpaid" --> E["Expire attempt and reserve a new one"]
    C -- "None" --> E
    E --> F["Create session and redirect to Stripe"]
    C -- "Already paid" --> G["Retrieve and validate session"]
    D --> H{"Browser return"}
    F --> H
    H -- "Cancel or no return" --> J["No automatic confirmation; inspect or retry"]
    H -- "Success with session ID" --> G
    G --> K{"Matching owner, application, attempt, metadata, amount, EUR, complete, paid and PaymentIntent?"}
    K -- No --> L["Reject or leave unconfirmed"]
    K -- Yes --> M["Persist succeeded payment and paid attempt"]
    M --> N["Eligible pending application can enter normal review"]
```

The server retrieves the session from Stripe; a redirect alone is not payment confirmation. Open sessions can be reused and a later retry can recover a paid session while the application remains payable. An administrator can also check a recorded attempt on the payment details page. Attempts without a recorded session ID still require manual investigation. Webhooks are deliberately disabled.

### Lecturer approval and rejection

```mermaid
flowchart TD
    A["Lecturer signs in and opens assigned queue"] --> B{"Assigned, pending, unarchived and paid?"}
    B -- No --> X["Ordinary decision denied"]
    B -- Yes --> C["Review application"]
    C --> D{"Approve or reject with reason?"}
    D -- "Missing rejection reason" --> X
    D -- Valid --> E{"Conditional pending and assignment update succeeds?"}
    E -- No --> Y["Conflict or stale decision rejected"]
    E -- Yes --> F["Persist approval or rejection and history"]
    F --> G["After-commit SSE notification is attempted"]
```

### Student withdrawal

```mermaid
flowchart TD
    A["Student signs in"] --> B{"Own application?"}
    B -- No --> X["Deny withdrawal"]
    B -- Yes --> C{"Individual or programme?"}
    C -- Individual --> D{"Pending individual application?"}
    D -- No --> X
    D -- Yes --> E["Mark withdrawn"]
    C -- Programme --> F["Withdraw remaining pending children"]
    F --> G["Already-decided children remain unchanged"]
    E --> H["Persist withdrawal and history"]
    G --> H
```

### Administrator correction

```mermaid
flowchart TD
    A["Administrator signs in and inspects application and history"] --> B{"Valid correction and reason?"}
    B -- No --> X["Reject"]
    B -- Yes --> C{"Version still current?"}
    C -- No --> Y["Reject conflicting update"]
    C -- Yes --> D["Persist correction and history"]
    D --> E["Updated decision; separate from ordinary review"]
```

Administrative correction currently differs from the ordinary paid/pending decision gate. The permitted override and timestamp policies remain institutional decisions; the diagram does not imply that these issues are resolved.

### Administrator archive and restore

```mermaid
flowchart TD
    A["Administrator selects application"] --> B["Archive active application"]
    B --> C["Archived overlay; underlying decision retained"]
    C --> D["Administrator requests restore"]
    D --> E{"Pending conflict or invalid restore?"}
    E -- Yes --> F["Restore rejected"]
    E -- No --> G["Remove archive overlay; preserve decision and history"]
```

Conflict enforcement depends on the installed database guard. Archived document access policy remains unresolved.

### Administrator refund

```mermaid
flowchart TD
    A["Administrator selects payment and refund amount"] --> B{"Authenticated enabled administrator and eligible payment?"}
    B -- No --> X["Reject"]
    B -- Yes --> C["Reserve refund with authenticated administrator ID"]
    C --> D["Send Stripe refund request"]
    D -- "Timeout or uncertain" --> E["Reservation remains pending; reconcile before retry"]
    D -- "Refund ID returned" --> F["Record processing; not confirmed success"]
    F --> G["Administrator requests Stripe status check"]
    E --> G
    G --> H{"Refund ID, metadata, payment intent, amount and currency match?"}
    H -- No --> I["Reject; investigate with Stripe"]
    H -- Yes --> J["Record verified status; no automatic polling"]
```

On the payment details page, use **Check Stripe status**. If an uncertain reservation has no stored Stripe refund ID, first identify its ID in Stripe and enter it; the server verifies its local refund metadata, PaymentIntent, amount and currency before recording status. If no matching ID can be identified, the reservation remains pending and requires investigation; do not blindly retry. There is no automatic polling, and a conflicting terminal status requires manual investigation. This path has not been verified against Stripe or real databases.

The workflows show operational request paths. The [state transitions](./State%20Matrix/02-state-transition-matrix.md), [permissions](./State%20Matrix/03-permission-matrix.md), [business rules](./State%20Matrix/04-business-rule-matrix.md), [exceptional scenarios](./State%20Matrix/05-exceptional-scenarios.md) and [concurrency analysis](./State%20Matrix/06-concurrency-analysis.md) describe their detailed behavior. The [gap analysis](./State%20Matrix/08-gap-analysis-report.md) records issues and the [verification register](./State%20Matrix/09-verification-execution-register.md) records execution and evidence.

## Application State Matrix

These are the implemented states of each module postponement, including the module records within a programme application.

| State | Meaning | Stored `Approved` value |
|---|---|---|
| Pending | Initial state; awaiting a decision | `False` |
| Approved | Approved by a lecturer or administrator | `True` |
| Rejected | Rejected with a reason | `Rejected` |
| Withdrawn | Withdrawn by the student or set by an administrator | `Withdrawn` |

**Decision transition matrix:** rows are the current state; columns are the next state. A dash means no state change.

| Current \ Next | Pending | Approved | Rejected | Withdrawn |
|---|---|---|---|---|
| **Pending** | — | Lecturer/admin decision or admin correction | Lecturer/admin decision or admin correction | Student withdrawal or admin correction |
| **Approved** | Admin correction | — | Admin correction | Admin correction |
| **Rejected** | Admin correction | Admin correction | — | Admin correction |
| **Withdrawn** | Admin correction | Admin correction | Admin correction | — |

- A student submission or administrator-created application starts as **Pending**.
- Ordinary lecturer/admin decisions require a non-archived, paid application. A lecturer must be assigned to it; rejection requires a reason.
- Only the owning student can withdraw a pending, non-archived application.
- An administrator can correct a decision separately, with a correction reason; changing to Rejected also requires a rejection reason.

**Programme applications:** the overall status is calculated from their module applications; it is not a separate stored decision.

| Overall state | Meaning |
|---|---|
| Pending | No modules, or all non-withdrawn modules are pending |
| In progress | Some modules are pending and at least one has been approved or rejected |
| Approved | All non-withdrawn modules are approved |
| Rejected | All non-withdrawn modules are rejected |
| Withdrawn | All modules are withdrawn |
| Decided (partly approved) | No modules are pending, and non-withdrawn modules have mixed decisions |

Withdrawing a programme application withdraws its pending modules; already decided modules remain unchanged.

**Archive status** is separate from the decision. Only an administrator can archive or restore an application.

| Current \ Next | Not archived | Archived |
|---|---|---|
| **Not archived** | — | Archive |
| **Archived** | Restore | — |

Archiving or restoring does not change the decision; restoration can fail if it conflicts with another pending application. **Payment status** is also separate from the application decision.

<a id="concurrency-and-transaction-analysis"></a>

## 06 — Concurrency and Transaction Analysis

| Operation | Implemented concurrency or transaction behaviour |
|---|---|
| Application submission | Submission locks the student row before checking limits and duplicates. Database guards also check for conflicting pending applications. |
| Lecturer decisions | The update requires the application still to be pending and unarchived; a stale decision cannot overwrite a completed decision. |
| Decisions, corrections, withdrawal and archive | Decision, withdrawal and archive updates advance the application version. Administrative corrections and lecturer reassignment use the version to detect concurrent changes. |
| Payment checkout | Payment reservation locks the payment record and reuses an existing pending attempt. Stripe session creation happens outside the reservation transaction with a persisted idempotency key. |
| Payment confirmation | Payment and attempt records are locked when recording a confirmed payment. Repeated confirmation of the same payment is handled without recording a different payment as the same success. |
| Refunds | A payment lock serializes refund reservations. Stripe is contacted outside the reservation transaction, and verified reconciliation updates the refund under a lock. |
| Registration replacement | The student row is locked while registrations are checked and replaced in a transaction. The confirmation flag is not a version check, so a later valid replacement can overwrite an earlier one. |
| Active enrolment | Setup and reset scripts include a database uniqueness safeguard for active student/programme enrolments. Existing databases require the applicable migration. |
| Administrator accounts | A shared guard serializes application account changes before checking that at least one enabled administrator remains. |
| Notifications | Lecturer email delivery uses a separate claim transaction. An interrupted worker can leave a claim unresolved; an administrator can record a checked outcome without resending. In-app SSE notifications are delivered after commit from an in-memory queue. |

Database-specific concurrency and installed-schema behaviour still require verification on MySQL and PostgreSQL. Database transactions do not make external Stripe calls or email delivery transactional.

## State Management, Gap Analysis and Verification

The following reports document the application's observed states, transitions, permissions, business rules, concurrency considerations and verification programme. Original audit findings are historical; consult their later dispositions and the execution register for current evidence.

**Outstanding:** Institutional decisions are needed on administrator overrides, archived-document access, late payments and programme-approval consequences. MySQL/PostgreSQL migrations and concurrency, Stripe test mode, actual email delivery and Mermaid rendering remain unverified. Notification recovery is manual. The latest isolated HSQLDB suite ran 240 tests with no failures or errors and four skipped; browser workflows and the configured-database diagnostic were excluded. No MySQL or PostgreSQL migration was applied. Existing databases require the documented migrations before deployment, after backup and review. No webhook configuration was changed.

1. [State Inventory](./State%20Matrix/01-state-inventory.md)
2. [State Transition Matrix](./State%20Matrix/02-state-transition-matrix.md)
3. [Permission Matrix](./State%20Matrix/03-permission-matrix.md)
4. [Business Rule Matrix](./State%20Matrix/04-business-rule-matrix.md)
5. [Exceptional Scenarios](./State%20Matrix/05-exceptional-scenarios.md)
6. [Concurrency Analysis](./State%20Matrix/06-concurrency-analysis.md)
7. [Test Coverage Analysis](./State%20Matrix/07-test-coverage-analysis.md)
8. [Gap Analysis Report](./State%20Matrix/08-gap-analysis-report.md)
9. [Verification Execution Register](./State%20Matrix/09-verification-execution-register.md)
10. [Verification Programme Flowchart](./State%20Matrix/10-verification-programme-flowchart.md)
11. [Verification State Matrix](./State%20Matrix/11-verification-state-matrix.md)

### Verification and defect-resolution workflow

The repository's [State Matrix documentation](./State%20Matrix/09-verification-execution-register.md) separates static defect findings from repeatable runtime verification. It uses three verification passes:

1. **Pass 1 - local MySQL, no live Stripe:** authentication, roles, registrations, application workflows, payment gating with controlled records or test doubles, decisions, archive/restore, concurrency and notifications.
2. **Pass 2 - local MySQL and Stripe test mode:** Checkout creation and return/session validation, cancellation, retry and uncertain outcomes, refunds and payment notifications.
3. **Pass 3 - authorized Heroku/PostgreSQL:** deployed configuration, migrations, constraints, core workflows, concurrency, payment/recovery behavior and conditional webhook behavior.

Use the [execution register](./State%20Matrix/09-verification-execution-register.md) as the source of current status, the [verification flowcharts](./State%20Matrix/10-verification-programme-flowchart.md) for the recommended sequence and the [verification state matrix](./State%20Matrix/11-verification-state-matrix.md) for state and actor expectations. The [test coverage report](./State%20Matrix/07-test-coverage-analysis.md) distinguishes identified tests from tests actually executed, and the [gap analysis](./State%20Matrix/08-gap-analysis-report.md) preserves findings G01-G15.

Defect resolution follows the documented evidence, status and run-history process:

* Do not change an original G01-G15 classification to indicate that a separate check passed.
* Record runtime results only in a run under [State Matrix/verification-history](./State%20Matrix/verification-history/) using a new `RUN-YYYYMMDD-PASS-NNN.md` identifier.
* Never overwrite a previous run. Append interrupted or resumed work; use a new run ID for a rerun.
* Use only `NOT STARTED`, `IN PROGRESS`, `PASS`, `FAIL`, `BLOCKED`, `DEFERRED`, and `NOT APPLICABLE`.
* Keep HSQLDB, local MySQL, Stripe test mode and authorized Heroku/PostgreSQL results separate. A pass in one environment does not establish a pass in another.
* Mark policy-dependent behavior `BLOCKED` when an institutional decision is missing rather than inventing the intended rule.
* Begin remediation or database changes only after the relevant finding and expected behavior are recorded; do not treat the documentation as approval for a deployed or production operation.

The initial Pass 1 item is P1-001, authentication and role boundaries. It remains `NOT STARTED` until it is verified in a disposable local MySQL environment. No verification run or PASS/FAIL result is implied by this workflow documentation.

---

<a id="transaction-management-and-business-workflows"></a>

## 8. Transaction Management

<a id="transaction-architecture"></a>

The application uses `JpaTransactionManager`, which binds one JPA `EntityManager` (and its JDBC connection) to each Spring transaction. Annotation-driven transactions are enabled in `root-context.xml`:

- `tx:annotation-driven`
- Transaction manager: `transactionManager`
- CGLIB proxying: `proxy-target-class="true"`

The service layer owns logical business transactions. `PostponementServiceImpl` is class-level `@Transactional(readOnly = true)`. Selected mutation methods override this with `@Transactional(rollbackFor = Exception.class)`, including postponement submission and decision methods.

Repositories participate in the surrounding Spring transaction when they use `Propagation.REQUIRED`. `TransactionTemplate` is configured but should only be used for an explicit programmatic transaction need; it is not needed to replace the declarative postponement workflows.

### Propagation used by postponement repositories

| Propagation | Meaning |
|---|---|
| `REQUIRED` | Join the existing service transaction, or create a transaction if one does not exist |
| `REQUIRES_NEW` | Suspend the existing transaction and commit or roll back independently |

The postponement and administrator CRUD repository implementations use `REQUIRED` for participating database operations.

Current relevant usage includes:

- Module and programme submission operations: `REQUIRED`
- `updatePostponementStatusIfPending(...)`: `REQUIRED`
- `createPostponementGetId(...)` and `getPostponement(...)`: `REQUIRED`
- Postponement list, lookup, delete, and legacy update methods: `REQUIRED`

`REQUIRES_NEW` is independent transaction behaviour. The local implementation has removed independent repository transaction propagation for postponement and administrator CRUD operations so those writes participate in the surrounding service transaction.

### Transaction lifecycle

![Transaction Lifecycle](./assets/images/transaction-lifecycle/lifecycle-white.jpeg#gh-light-mode-only)
![Transaction Lifecycle](./assets/images/transaction-lifecycle/lifecycle-dark.jpg#gh-dark-mode-only)

The browser/controller layer receives the request and performs the validation present in each flow. The controller calls the service proxy, which establishes the Spring transaction before invoking the service method. The service coordinates the operation; the JPA repositories perform database operations through the shared `EntityManager`. State changes that must apply only in a given state (decide, withdraw, archive) are single conditional JPQL `UPDATE` statements, so the "still pending" check stays atomic; the repositories flush before and clear the persistence context after such bulk statements so later reads in the same transaction see the new state. Entities are returned detached, so the view layer never triggers lazy loading. When the transaction boundary is reached, a successful operation commits and an applicable exception causes rollback. Repository operations marked `REQUIRED` join this surrounding service transaction.

The controller must not display a success response after a database operation that failed and propagated an exception.

### Administrator operations: intended transaction policy

This is guidance for identifying business transaction boundaries. Postponement and administrator CRUD repository operations now use `REQUIRED` so they participate in surrounding Spring transactions.

| Operation | Intended policy |
|---|---|
| Single-row student, lecturer, or module CRUD | An encompassing business transaction is needed when dependent writes are added |
| Programme update with dependent associations | One service transaction across related writes |
| Postponement creation | One service transaction across related database writes |
| Approval or rejection | One service transaction across the decision and any related writes |
| Read-only lists and lookups | Use `readOnly = true` where compatible |

An identified multi-record operation should report failure without leaving a partial update; this requires verification for each operation.

---

## 9. Transaction Guarantees

### Database transaction guarantees

Spring and the relational database provide or help to provide:

- **Atomicity:** all operations in a successfully managed database transaction commit together, or the transaction rolls back.
- **Consistency:** constraints and application validation help preserve a valid database state.
- **Isolation:** concurrent transactions are isolated according to the database isolation level and locking behaviour.
- **Durability:** committed database changes persist according to the relational database engine.

The HSQLDB integration tests demonstrate selected service commit, rollback, filesystem-cleanup and concurrent-decision behaviour within the test environment. They do not demonstrate every workflow, MySQL concurrency scenario, crash scenario, or actual SMTP delivery.

### Business-process limitations

A database transaction does not cover the whole business process. It does not cover:

- PDF validation
- Filesystem or Google Drive document writes
- SMTP delivery
- Browser response rendering

Therefore the application does not currently provide full ACID-style guarantees across database, document storage, and email operations. Database atomicity and end-to-end business atomicity must be described separately.

---

<a id="supporting-documents-and-email"></a>

## 10. Filesystem and Email Operations

### Supporting PDF storage

For local development, supporting PDFs are stored as `WEB-INF/uploadedForms/<Pos_ID>.pdf` when the filesystem storage configuration is used. The Heroku deployment is configured for private Google Drive storage, with Drive file IDs stored in PostgreSQL. Upload/download against the live Google Drive folder has not been independently verified. Programme postponements use one PDF for each generated postponement ID. Uploads are limited to 5 MB and checked for a `%PDF-` header and `%%EOF` marker; these checks do not replace full PDF parsing or malware scanning.

The transactional service registers cleanup for files created by a submission if its database transaction rolls back. Cleanup failures are logged. Neither the filesystem nor Google Drive is a transactional resource: process crashes, unknown upload or transaction outcomes, and failed cleanup can leave documents and database records inconsistent.

### Email notification

The controller calls `Mail.sendModulePostponementMail(...)` or `Mail.sendProgrammePostponementMail(...)` after submission. Email delivery is an external SMTP side effect.

The controller sends email only after the transactional submission service returns successfully. SMTP remains outside the transaction: delivery failure is logged and shown as a warning without reversing the committed submission. There is no durable outbox or retry mechanism.

After a browser return verifies and commits payment, the payment controller claims the lecturer notification once in the database, then emails the existing lecturer-specific module summaries. Repeated or concurrent returns do not repeat the attempt. Administrators can see **Lecturer notification** on payment details:

- `PENDING`: no attempt has been claimed. For a paid payment this needs checking, especially after an interrupted return.
- `CLAIMED`: an attempt started but its outcome was not recorded; delivery may have occurred.
- `SENT`: the configured SMTP sender accepted all messages; this is not proof of delivery.
- `FAILED`: at least one recipient failed or the recipients could not be determined. Some messages may already have been sent.
- `LEGACY`: the payment existed before the migration and is excluded from automatic notifications.

There are no automatic retries: administrators must reconcile `PENDING`, `CLAIMED`, `FAILED`, and relevant `LEGACY` records using the application logs and mail system before contacting lecturers manually. For a `CLAIMED` record, stop the worker and check delivery to every lecturer first; the payment details page then lets an enabled administrator record `SENT` or `FAILED` without sending email. An active worker cannot be detected automatically, and a partial or uncertain send must not be blindly retried. A missing lecturer email is reported as a failure. SMTP test mode redirects messages to the configured test recipient and does not establish real lecturer delivery.

### Outstanding improvements

The following improvements are **not implemented**:

- Stage uploaded documents before final placement
- Prevent final publication when database work fails; coordinate final placement after successful commit
- Recover from process crashes or failed rollback cleanup
- Provide durable email delivery and retries
- Provide durable reconciliation of document uploads and database records
- Extend the existing application history into a comprehensive audit trail

An HSQLDB test covers a file collision and rollback cleanup; it cannot prove crash recovery or SMTP delivery.

---

<a id="transaction-test-matrix"></a>

## 11. Transaction Test Matrix

`PostponementTransactionTest` uses the real proxied Spring service, transaction manager, HSQLDB database writes and temporary files. It verifies database state through separate `JdbcTemplate` queries after service calls, without a test-level transaction. Test results are limited to the environment in which they run.

| Test | Operation and failure | Verified result | Status |
|---|---|---|---|
| `successfulSubmissionAndApprovalCommit()` | Creates a module postponement, then approves it; no injected failure | Commit: student ID is stored and status becomes `True` | Implemented and tested |
| `laterSubmissionFailureRollsBackEarlierInsert()` | Invokes the real batch-insert programme DAO, then injects an exception | Rollback: no postponements remain for the test student | Implemented and tested |
| `statusUpdateFailureRollsBackDecision()` | Performs a real status update, then injects an exception | Rollback: status remains `False` | Implemented and tested |
| `duplicateDecisionAndWrongLecturerAreRejected()` | Approves a postponement, then attempts further decisions including one with another lecturer ID | Validation: both later calls throw and status stays `True` | Implemented and tested; pending-record authorisation is covered separately below |
| `programmeSubmissionCommitsEveryRecordAndDocument()` | Submits a programme with two registered modules | Both generated records and their documents exist | Implemented and tested |
| `documentFailureRollsBackProgrammeAndRemovesOnlyNewFiles()` | A later generated document collides with an existing file | Database rows roll back, the new file is removed, and the existing file remains unchanged | Implemented and tested |
| `invalidRegistrationDoesNotCreateSubmission()` | Submits a mismatched module or a programme with no registrations | No postponements or documents are created | Implemented and tested |
| `assignedLecturerCanRejectAndOptionalReasonIsStored()` | Attempts an unauthorised pending decision, then rejects with the assigned lecturer | Unauthorised decision is rejected; lecturer and supplied reason are stored | Historical test reference; current rejection requires a reason |
| `concurrentDecisionsCannotBothSucceed()` | Competing approval and rejection on HSQLDB | Exactly one succeeds and its status and lecturer are stored | Implemented and tested on HSQLDB |
| `nonexistentPostponementDecisionMakesNoChange()` | Attempts to decide a missing postponement ID | A business exception is returned and no database change occurs | Implemented and tested |
| `duplicatePendingSubmissionIsRejected()` | Submits the same module twice while the first remains pending | The duplicate is rejected and only one postponement remains | Implemented and tested |

### Outstanding test coverage

| Capability | Status |
|---|---|
| Successful programme submission and generated records | Tested for a two-module programme |
| Checked-exception rollback | File-collision `IOException` rollback tested; other checked failures not exhaustively tested |
| Nonexistent postponement decision | Missing-row translation and no-change behavior are tested |
| Wrong lecturer deciding a pending postponement | Assigned-lecturer scope is tested at service level |
| Dedicated rejection success test | Current ordinary rejection requires a reason; see the REST and decision security tests |
| Rejection failure after an earlier database write | Outstanding |
| Concurrent approval/rejection attempts | Tested on HSQLDB; MySQL-specific verification outstanding |
| Concurrent duplicate decisions | Conflicting approval/rejection attempts are tested; dedicated same-outcome concurrency remains outstanding |
| Document persistence success/failure | Programme success and collision/rollback tested; crash recovery outstanding |
| Email delivery success/failure | Controller failure handling tested with a stub; actual SMTP delivery and durable retry outstanding |

### Original acceptance-case reference

The original README grouped the desired scenarios under the labels below. These are acceptance goals, not blanket claims that the cases passed. The implemented tests and their exact scope are listed above.

| Cases | Acceptance goal | Current evidence or gap |
|---|---|---|
| S1 | Successful module and programme submissions commit their records | Module database submission and programme submission with documents tested |
| S2-S3 | A failure after a submission write rolls back earlier writes | Batch DAO failure and programme document-collision rollback tested |
| S4 | A later document-reference write failure rolls back earlier writes | PostgreSQL stores the Drive ID in the postponement record; real Drive failure handling remains unverified |
| S5 | A checked exception rolls back submission | Document-collision `IOException` tested |
| A1 | Successful approval commits the decision | Module postponement approval tested |
| A2-A3 | Failure during or after a status write rolls back the decision | Injected failure after a status update tested |
| A4 | A decision on a missing postponement makes no changes | Missing-row exception and no-change behavior tested |
| A5-A6 | Duplicate or conflicting decisions do not change an already-decided record | Sequential and concurrent conflicting attempts tested on HSQLDB |
| R1-R6 | Rejection succeeds or rolls back fully on staged failures | Rejection success tested; dedicated rejection failure injection outstanding |
| Admin | Failure after an earlier write in a multi-record administrator operation rolls back all writes | Requires an identified operation and a dedicated test |

Test-level `@Transactional` must not conceal the service proxy's commit or rollback behaviour. Independent database verification is important because it demonstrates that an operation really committed or rolled back in the database rather than only returning a method result or retaining test-runner transaction state.

---

<a id="failure-handling"></a>

## 12. Failure Handling

Service methods that are mutation workflows use `rollbackFor = Exception.class` so checked business failures can also mark the transaction for rollback.

`InvalidPostponementStateException` represents invalid or conflicting postponement decisions. The controller catches decision failures and adds an error message to the model.

Controllers should catch only appropriate request/business exceptions, add diagnostic information to the model or logs, avoid exposing database details, and never display success after rollback.

Submission validation, database and file errors return an error view and do not send the admissions notification. SMTP failure after commit is logged and shown as a warning; the committed postponement is not rolled back. Rollback cleanup is best effort, not a substitute for transactional filesystem storage.

---

## 13. Implemented vs Outstanding Functionality

| Capability | Status |
|---|---|
| Spring MVC application | Implemented |
| Root/child application contexts | Implemented |
| Application persistence | JPA/Hibernate repositories; JDBC remains in Spring Security authentication |
| JDBC-backed Spring Security | Implemented |
| Module postponement submission | Implemented |
| Programme postponement submission | Implemented |
| Supporting PDF upload | Implemented |
| Admissions email notification | Implemented |
| Service-level transactions | Implemented for selected workflows |
| Conditional decision updates | Implemented |
| Approval and rejection states | Implemented |
| Decision authorisation | Lecturer identity must match the postponement's assigned lecturer; administrators may oversee decisions |
| Failure-injection rollback tests | Implemented for selected workflows |
| Dedicated concurrency tests | Conflicting decisions tested on HSQLDB; MySQL testing outstanding |
| Checked-exception rollback tests | Document-collision rollback tested |
| Atomic PDF/database coordination | Not fully atomic; rollback cleanup implemented |
| Email processing | Sent after service commit; durable retries outstanding |
| Rejection-reason persistence | Required for an ordinary rejection and stored on the postponement |
| Decision-history audit trail | Selected application events are recorded; a comprehensive audit is not established |
| Separate document-reference table | Not implemented |
| Administrator URL enforcement | `/admin/**` management routes require `ROLE_ADMIN`; student postponement submissions and lecturer decision routes have more specific rules |

---

<a id="database"></a>

## 14. Database

For fresh databases, see the consolidated [MySQL](#mysql-setup) and [PostgreSQL](#postgresql) setup instructions below. `DatabaseSetup.sql` targets the previous MySQL `spring_project` database and is retained as a fallback.

For an existing MySQL or PostgreSQL database, back it up and apply `add-postponement-decision-details.sql` **once** before running the updated application. It adds nullable `Decision_Lect_ID` and `Rejection_Reason` columns; existing decisions remain without recorded details. Do not apply it to a new database already created with the updated schema. The migration is not run automatically.

For an existing MySQL database, also apply `add-password-hash-support.sql` once before password hashes are written, after taking a backup. For PostgreSQL, use `ALTER TABLE users ALTER COLUMN password TYPE VARCHAR(100);`. Successful authentication transparently upgrades legacy plaintext passwords to BCrypt; already encoded passwords continue to authenticate.

The principal tables are:

| Table | Responsibility |
|---|---|
| `postponements` | Postponement request, coordinator, module, status, decision lecturer, and optional rejection reason |
| `student` | Student records |
| `lecturer` | Lecturer records |
| `academic_programme`, `programme_year` | Programmes and their years |
| `module_catalogue`, `programme_module`, `module_offering` | Module catalogue, programme associations and CRN offerings |
| `programme_enrollment`, `module_registration` | Student enrolments and module registrations |
| `academic_year`, `academic_semester` | Academic calendar and semesters |
| `programme_application`, `postponement_history` | Group applications and application history |
| `payments`, `payment_attempts`, `refunds` | Payment obligations, attempts and refunds |
| `users` | Login accounts |
| `user_roles` | Spring Security roles |

Supporting PDF bytes are not stored in these tables. PostgreSQL postponement records store Drive file IDs; local MySQL continues to use filesystem names and has no document-reference table.

### Postponement status

The `Approved` column is a bounded string in the current MySQL setup and in HSQLDB test setup:

- `False`: pending
- `True`: approved
- `Rejected`: rejected
- `Withdrawn`: withdrawn

The test schema uses `VARCHAR_IGNORECASE(10)`; the MySQL setup uses `VARCHAR(10)`.

The HSQLDB test schema is defined in `src/test/resources/test-schema.sql`. It includes the application tables and authentication tables needed by the integration tests, but it does not reproduce every MySQL-specific engine or foreign-key characteristic.

In particular:

- HSQLDB uses an identity definition for `Pos_ID`.
- MySQL uses a composite primary key for postponements and includes a postponement-to-module foreign key; the HSQLDB test table uses `Pos_ID` as its sole primary key and omits that foreign key.
- MySQL semester dates use enumerated values; the HSQLDB schema uses bounded strings.
- HSQLDB status comparison is case-insensitive because `VARCHAR_IGNORECASE` is used.
- MySQL is configured with `InnoDB` for the production-style schema.
- MySQL foreign-key and locking behaviour may differ from HSQLDB.

MySQL concurrency and locking behaviour therefore should not be assumed to have been fully proven solely by HSQLDB tests.

---

## Database Installation and Default Test Accounts

This area covers creating and configuring either MySQL or PostgreSQL. Install the appropriate database server and command-line client first. Run the commands from the repository root, and use a disposable database for initial testing. These instructions do not migrate existing data.

**Fresh development setup:** use exactly one script: [MySQL](./DatabaseSetup-postponement_system_v2.sql) or [PostgreSQL](./DatabaseSetup-postgresql.sql). Each contains its complete schema and development data; the PostgreSQL script also includes its duplicate-submission guard and **deletes the existing public schema and its dependent objects**. Both create publicly documented development accounts, including an administrator: **never run either seeded script against production or Heroku**. Provision production accounts and data securely.

**Maintenance rule:** whenever a change adds or changes database tables, columns, indexes, constraints, triggers, or required development data, update and verify both fresh-setup scripts as part of the same change, as applicable to each database. Update `test-schema.sql`, test fixtures, and the relevant existing-database migrations as necessary. Do not rely on fresh-setup scripts to upgrade existing databases.

**MTU development reset:** [MySQL reset](./seed-data/Postponement-MySQL-MTU-Reset.sql) and [PostgreSQL reset](./seed-data/Postponement-PostgreSQL-MTU-Reset.sql) recreate each database with the MTU development seed. Both scripts are destructive and are for disposable local/development databases only; never run them against a deployment or production database.

To reset a local MySQL database with the MTU seed, run:

```powershell
cmd.exe /c 'mysql -h 127.0.0.1 -P 3307 -u root -p < "seed-data\Postponement-MySQL-MTU-Reset.sql"'
```

This drops and recreates `postponement_system_v2`, so verify the database name and target server before running it. The script creates known development accounts and synthetic MTU academic data and must not be used against a deployment or production database.

The obsolete MTU Python updater has been removed; maintain the reset and fresh setup scripts directly.

<a id="upgrade-database-postponement_system_v2"></a>
<a id="mysql-setup"></a>

### MySQL setup

**Why it exists.** The upgraded application adds programme grouping, lecturer assignments, application tracking and history, and archiving (new tables and columns). Instead of migrating the existing database in place, the upgrade uses a new, independent database named **`postponement_system_v2`**. The previous database, **`spring_project`**, is retained unchanged as a fallback.

This creates a clean database with the default development data. It does **not** copy student applications or historical decisions from `spring_project`.

**Create it.** Ensure MySQL Server is running and `mysql` is available. The script is [`DatabaseSetup-postponement_system_v2.sql`](./DatabaseSetup-postponement_system_v2.sql). From PowerShell, run the following as an account that may create databases; replace `root` and port `3307` if your setup differs:

```powershell
cmd.exe /c 'mysql -h 127.0.0.1 -P 3307 -u root -p < "DatabaseSetup-postponement_system_v2.sql"'
```

Enter the password at the prompt. The command uses `cmd.exe` because PowerShell does not support `<` input redirection. Check for errors before continuing.

Then provision the application's database user and grant it access to the new database, using the same privileges that user has on `spring_project`, for example:

```sql
GRANT SELECT, INSERT, UPDATE, DELETE ON `postponement_system_v2`.* TO '<application-user>'@'localhost';
```

The script:

- Creates `postponement_system_v2` if it does not exist (character set `utf8mb4`, collation `utf8mb4_unicode_ci`) and never drops anything.
- Creates the application and authentication tables, plus `payments`, `payment_attempts`, `refunds` and `stripe_webhook_events`.
- Inserts the MTU development data: six programmes, their programme years and module relationships, two academic years and six semesters, synthetic module offerings and CRNs, two student enrolments, two module registrations, six user accounts and their role assignments. It does not seed sample postponements or financial transactions.
- Contains unconditional foreign-key additions for the payment tables: **do not rerun it** against an existing schema or treat it as an upgrade script.

MySQL 5.7 parses but does not enforce the payment `CHECK` constraints; newer versions may enforce them. Fresh schema creation has also failed under MySQL 8.4's default foreign-key restriction. Test on a disposable database and check for partially created objects after errors; the payment integration is not ready for real payments.

MySQL Workbench is a client, not the database server. The previously documented local port `3307` belonged to MySQL 5.7; check your own server and version. Oracle's [Connector/J 9.7 release notes](https://dev.mysql.com/doc/relnotes/connector-j/en/news-9-7-0.html) specify MySQL 8.0 and later, while its [download page](https://dev.mysql.com/downloads/connector/j/) describes broader compatibility. Resolve that discrepancy before relying on 5.7 in production.

<a id="local-mysql"></a>
<a id="local-database"></a>

**Configure the connection.** Create the ignored `src/main/resources/prop.properties` with values appropriate for your MySQL server and application account:

```properties
jdbc.driverClassName=com.mysql.cj.jdbc.Driver
jdbc.url=jdbc:mysql://localhost:3307/postponement_system_v2
jdbc.username=<local-database-user>
jdbc.password=<local-database-password>
```

Do not commit credentials. The file is read when the application starts, so restart or redeploy after changing it. An enabled `DATABASE_URL` selects PostgreSQL instead of these MySQL settings. See [local environment variables](#local-environment-variables) for the `.env` opt-in.

**Start the application.** Build and start it as described in [Building and Running](#17-building-and-running), with `prop.properties` pointing at `postponement_system_v2`. An environment `DATABASE_URL` (PostgreSQL) takes precedence over `prop.properties` if it is set.

**Initial login accounts.** All six accounts use the development password `123456`:

| Username | Role | Use for |
|---|---|---|
| `R0004444`, `R0020934` | Student (`ROLE_USER`) | Submitting and tracking applications |
| `L001`, `L002`, `L003` | Lecturer (`ROLE_LECTURER`) | Reviewing and deciding assigned applications |
| `ADMIN` | Administrator (`ROLE_ADMIN`) | Managing records, assignments, accounts and overrides |

Replace these credentials before any real use.

**Tests.** Repository and browser tests use in-memory HSQLDB; the Spring context diagnostic can initialize the configured application data source. Never point database-mutating tests at a production or shared database.

**Historical verification.** Before the payment additions, an earlier version of the script was tested against a throwaway MySQL 5.7 server and its development accounts were used to sign in. Those results do not verify the current payment-enabled script or the JPA payment workflows.

**Fallback and cautions.**

- `spring_project` was not modified. To go back, set `jdbc.url` to `spring_project` again. Note that the upgraded application needs the new columns and tables, so it only runs against `spring_project` after `add-assignments-and-tracking.sql` has been applied to it, which has not been done.
- Uploaded supporting PDFs are stored as `<postponement id>.pdf` in the webapp's `WEB-INF/uploadedForms` folder and an existing file is never overwritten. `postponement_system_v2` numbers postponements from 782 as the previous setup did, so if the same deployed webapp folder was also used with `spring_project`, a leftover PDF with the same id would make a submission fail. Use a clean deployment or upload folder for the new database.
- The sample postponement (id 1) has no supporting PDF.

<a id="heroku-postgresql"></a>

### PostgreSQL

When `DATABASE_URL` is set in the process environment or loaded through the explicit `.env` opt-in, the application selects PostgreSQL instead of `prop.properties`. For a new Heroku environment, provision Heroku Postgres and use its `DATABASE_URL` config var. For local use, add a connection URL to the ignored `.env` file:

```properties
DATABASE_URL=postgres://<database-user>:<database-password>@<host>:<port>/<database>
```

Replace the placeholders; URL-encode special characters in credentials. Do not commit the file or put real credentials in shell history. Enable `.env` loading as described in [local environment variables](#local-environment-variables); existing environment variables take precedence.

**Create an empty database.** Install and start PostgreSQL 18 with ICU support and make `psql` available. For example, connect to a local server as a user permitted to create databases, replacing the host, port and username for your environment:

```powershell
psql --host=127.0.0.1 --port=5432 --username=YOUR_ADMIN --dbname=postgres --password
```

At the `psql` prompt, create a new database and exit:

```sql
CREATE DATABASE postponement_system;
\q
```

Provision an application database account and grant it the permissions required to connect and use the schema. The account running the setup script must be allowed to drop and create the public schema and create the required schema objects and triggers.

**Create or reset the schema.** Confirm the destination is a disposable development database before running [`DatabaseSetup-postgresql.sql`](./DatabaseSetup-postgresql.sql). It drops and recreates the public schema, deleting its objects, data and dependent objects; it does not drop the database. The following example prompts for the database user's password; adjust the host, port, user and database:

```powershell
psql --host=127.0.0.1 --port=5432 --username=YOUR_DATABASE_USER --dbname=postponement_system --password -v ON_ERROR_STOP=1 -f .\DatabaseSetup-postgresql.sql
```

PostgreSQL 18 is required for the existing programme-code `LIKE` query with a case-insensitive ICU collation. The script creates the application, authentication and payment tables, the duplicate-submission guard and the same development data as the MySQL setup, in one transaction. It is not an upgrade script. **Do not run it on Heroku or any production database:** it deletes data and creates known development accounts. It adds PostgreSQL triggers for the legacy `postponements.Module_ID` relationship.

For an existing PostgreSQL database that still needs the duplicate guard, use [the separate guard migration](./add-postponement-duplicate-guard-postgresql.sql) after backing up and stopping all writers. It refuses to proceed if conflicting pending records exist. Application roles that write postponements need permission to lock the relevant student row and read, insert and update the guard table.

**Verification and limitations.** Before the payment additions, schema and representative data operations were checked against an isolated PostgreSQL 18 instance. Those checks do not verify the current payment-enabled schema or every PostgreSQL workflow. The schema uses a case- and accent-insensitive ICU collation for identifiers; it is not identical to MySQL `utf8_general_ci` for every Unicode character or trailing-space comparison.

### Administrator change guard for existing databases

Fresh setup and reset scripts include the singleton guard used to serialize application account changes. Before deploying to an existing database, back it up, stop all application writers, and rehearse the appropriate migration on a disposable copy: [MySQL](./database/migrations/mysql/V20270102__add_administrator_change_guard.sql) or [PostgreSQL](./database/migrations/postgresql/V20270102__add_administrator_change_guard.sql). The application account needs update permission on the guard table. All application instances must use the new guard; older versions and direct SQL changes bypass it. A missing guard causes account changes to fail. The migrations have not been applied or verified against MySQL or PostgreSQL.

### Payment schema for existing databases

Fresh setup scripts already contain payment tables and the lecturer-notification column; do not apply these migrations on top of a freshly created schema. For an existing MySQL or PostgreSQL database, back it up, stop all application writers, and rehearse the appropriate migrations on a disposable copy:

- [MySQL payment migration](./database/migrations/mysql/V20261226__add_payment_processing.sql)
- [PostgreSQL payment migration](./database/migrations/postgresql/V20261226__add_payment_processing.sql)

If the payment tables already exist, do not repeat the payment-table migration. Apply the corresponding new notification-status migration exactly once before deploying this version:

- [MySQL lecturer-notification migration](./database/migrations/mysql/V20261227__add_lecturer_notification_status.sql)
- [PostgreSQL lecturer-notification migration](./database/migrations/postgresql/V20261227__add_lecturer_notification_status.sql)

All existing payment rows, including unpaid ones, are marked `LEGACY` because earlier versions could already have emailed lecturers before payment. They will not be emailed automatically; reconcile them manually. New payment rows default to `PENDING`. Keep all application instances stopped until the migration and deployment are complete. MySQL DDL is not transactional, so check the schema before recovering from an interrupted migration.

### Normalised academic model (cutover complete)

**Existing databases:** the one-active-enrolment safeguard requires the [MySQL migration](./database/migrations/mysql/V20270103__unique_active_programme_enrollment.sql) or [PostgreSQL migration](./database/migrations/postgresql/V20270103__unique_active_programme_enrollment.sql). Back up, stop writers and rehearse on a disposable copy. First find and resolve duplicate active rows using `SELECT Student_ID, Programme_ID, COUNT(*) FROM programme_enrollment WHERE UPPER(Enrollment_Status) = 'ACTIVE' GROUP BY Student_ID, Programme_ID HAVING COUNT(*) > 1;`. The migrations reject existing duplicates; MySQL DDL is not transactional, so inspect the schema after a failure. Fresh setup and reset scripts include the safeguard. Neither migration has been applied or verified against MySQL or PostgreSQL.

**Admin, student and lecturer screens on the new model:** the Programmes, Modules and Students screens, the module detail and search pages, the student and lecturer dashboards, "My modules", the student "My applications" list, the lecturer pending/processed lists, the programme-application detail and `/admin/academic/assignments` (coordinators, offerings, unassigned offerings and lecturer reassignment) read and write the normalised tables. They keep the existing look and feel and always show programme name and code, year, module name and code, CRN, academic year, semester and lecturer, never internal ids. A programme is one record (for example `KCLDC`) with generated years 1..N; the legacy `KCLDC_Y1`..`KCLDC_Yn` rows are year rows of that programme.

**Cutover (Phase 7b):** the normalised tables are authoritative. The legacy `modules`, `programme`, `semester` and `registration` tables, the `migration_programme_map` table and the compatibility bridge are gone. `postponements.Programme_ID`, `Module_ID` and `CRN` and `programme_application.Programme_ID` are historical snapshot strings; only `postponements.CRN` has a foreign key (to `module_offering(CRN)`). `V20261231` verifies that every legacy module CRN has an offering and every legacy registration has a `module_registration`, and only then drops the legacy tables (in PostgreSQL it also drops the `check_postponement_module` trigger and function); it aborts without dropping anything if the check fails. The ordinary decision path does not delete module registrations; the intended consequences of programme approval remain an open policy question. When registrations are replaced, `postponement_academic_link.Registration_ID` is `ON DELETE CASCADE`, so its link row is removed while the postponement retains its module and CRN snapshot. Databases already migrated with the earlier `RESTRICT` key need that foreign key recreated with `ON DELETE CASCADE`. Fresh-setup scripts create the new schema directly and seed it with the dev data (accounts use the password `123456`, including `ADMIN`). Tests pass on HSQLDB only; the setup scripts and V20261228-V20261231 have NOT been run on a real MySQL or PostgreSQL, so rehearse on a copy and run the validation queries below first.

**Stage 7a integrity keys:** `V20261230` adds `fk_registration_offering` and `fk_postponements_offering`; the registration key is superseded by `V20261231` (the `registration` table is dropped) and `fk_postponements_offering` is included at the end of both fresh-setup scripts. Not yet run against a real MySQL or PostgreSQL.

**Phases 4-6 (first slice, read/create screens):** `AcademicController` adds `/admin/academic` (offerings per programme, plus a two-step review-then-confirm form for new offerings that shows every selected programme, year, module, CRN, semester and lecturer before saving), `/lecturer/offerings` and `/student/registrations`. `/admin/academic/setup` creates programmes (with their years), modules, academic years and semesters, and enrols and registers students by visible programme and CRN. All use one table that shows programme, year, module, CRN, academic year, semester and lecturer and no internal ids. The `/admin/postponement` screens read postponements together with the normalised offering data.

**Postponement detail:** the admin detail popup and the student application detail now show the module code and CRN, and, where the postponement is linked to a registration through `postponement_academic_link`, the programme year, academic year and semester.

**Phase 3 (backend, no UI yet):** JPA entities live in `com.postponementsystem.domain.academic`, persistence in `AcademicJpaRepository`, and the business rules (module belongs to programme, year within duration, unique CRN, one active enrolment per programme, registration only for the student's own programme) in `AcademicStructureService`. Read models such as `OfferingView` expose only academic identifiers (programme, year, module, CRN, academic year, semester, lecturer), never internal ids. This was the first, additive phase; all screens now use these tables (see the cutover note above).

`V20261228` creates and `V20261229` populates the normalised academic tables (`academic_programme`, `programme_year`, `module_catalogue`, `programme_module`, `academic_year`, `academic_semester`, `module_offering`, `programme_enrollment`, `module_registration`, the postponement and programme-application link tables, `user_account_identity` and `migration_programme_map`). They only add tables and rows. Fresh setup scripts already include them, so apply the migrations only to existing databases, in order, after a backup and a rehearsal on a copy. Both are safe to re-run.

- [MySQL schema](./database/migrations/mysql/V20261228__create_normalised_academic_schema.sql) and [data migration](./database/migrations/mysql/V20261229__migrate_academic_data.sql)
- [PostgreSQL schema](./database/migrations/postgresql/V20261228__create_normalised_academic_schema.sql) and [data migration](./database/migrations/postgresql/V20261229__migrate_academic_data.sql)
- Validation (read-only; section B queries should return no rows): [MySQL](./database/validation/mysql-normalisation-validation.sql), [PostgreSQL](./database/validation/postgresql-normalisation-validation.sql)

Review the assumptions at the top of the data migration (academic year 2026/27, semester mapping, placeholder programme names) and the design in [Normalisation-Phase1-Design.md](./implementations/Normalisation-Phase1-Design.md). Backend, screens and the Phase 7 cutover are implemented (in-memory tests only). Keep both setup scripts, the migrations and `src/test/resources/test-schema.sql` in step when changing this model.

The migrations and payment workflows have not been verified against live MySQL or PostgreSQL. Do not use the payment implementation for real payments. Stripe settings are documented under [Stripe configuration](#stripe-configuration).

### Previous database installation (spring_project, fallback)

The installation script is [`DatabaseSetup.sql`](./DatabaseSetup.sql). It targets the MySQL database `spring_project` and:

- Creates `spring_project` if it does not exist.
- Uses `spring_project`.
- Creates all nine application tables.
- Inserts the default academic records, accounts, roles and pending postponement.
- Uses `INSERT IGNORE` for seed rows so existing matching keys are not overwritten.
- Preserves existing database objects and records; it does not drop the database.

Run the script from MySQL 5.x or a compatible client:

```powershell
cmd.exe /c 'mysql -u YOUR_DATABASE_USER -p < "DatabaseSetup.sql"'
```

The script is intended for a fresh development database. If you need to migrate an existing database, back it up first and use the migration scripts described in [Database](#14-database).

After installation, verify the account and role mapping:

```sql
SELECT
    u.USER_ID,
    u.USERNAME,
    u.ENABLED,
    r.AUTHORITY
FROM users u
JOIN user_roles r ON u.USER_ID = r.USER_ID
ORDER BY u.USER_ID;
```

Verify the pending application:

```sql
SELECT * FROM postponements;
```

Verify the academic tables:

```sql
SELECT * FROM student;
SELECT * FROM lecturer;
SELECT * FROM modules;
SELECT * FROM programme;
SELECT * FROM registration;
SELECT * FROM semester;
```

Expected installed counts are 2 students, 3 lecturers, 4 module offerings, 2 programmes, 4 semesters, 3 registrations, 6 users, 6 role assignments and 1 postponement.

### Database structure

| Table | Purpose |
|---|---|
| `postponements` | Student applications, assigned lecturer, status, decision lecturer and rejection reason |
| `lecturer` | Lecturer academic/personnel records |
| `modules` | Module offerings and their CRN, lecturer and semester |
| `programme` | Programme years and coordinating lecturer |
| `registration` | Student module registrations and programme associations |
| `semester` | Academic semesters associated with programmes |
| `student` | Student academic/personnel records |
| `users` | Spring Security login usernames, BCrypt passwords and enabled status |
| `user_roles` | Spring Security authorities associated with login accounts |

The `student` and `lecturer` tables contain academic/personnel information. Login credentials come from `users`, and role authorities come from `user_roles`.

### Default academic data

**Students**

| Student ID | Name | Email |
|---|---|---|
| `R0004444` | Bill O'Donoghue | `billodonoghue17@myCIT.ie` |
| `R0020934` | Jean Maguire | `jeanmaguire6@myCIT.ie` |

**Lecturers**

| Lecturer ID | Name | Email |
|---|---|---|
| `L001` | Mary Griffin | `MaryGriff@myCIT.ie` |
| `L002` | John Murphy | `JohnM@myCIT.ie` |
| `L003` | David Johnson | `DaveJohnson2@myCIT.ie` |

**Module offerings**

| Module ID | CRN | Name | Lecturer | Semester |
|---|---:|---|---|---|
| `COMP8016` | 22780 | Business Intelligence | `L002` | `KCLDC_Y4_S1` |
| `COMP8016` | 24249 | Business Intelligence | `L002` | `KCMSD_Y5_S2` |
| `COMP8038` | 23317 | Cloud Computing with Python | `L001` | `KCLDC_Y4_S1` |
| `COMP8040` | 24248 | Cloud Application Frameworks | `L001` | `KCMSD_Y5_S2` |

**Programmes and semesters**

| Programme | Years | Coordinator |
|---|---:|---|
| `KCLDC_Y4` | 4 | `L002` |
| `KCMSD_Y5` | 5 | `L001` |

| Semester | Programme | Start | Finish |
|---|---|---|---|
| `KCLDC_Y4_S1` | `KCLDC_Y4` | Sept | Dec |
| `KCLDC_Y4_S2` | `KCLDC_Y4` | Jan | May |
| `KCMSD_Y5_S1` | `KCMSD_Y5` | Jan | May |
| `KCMSD_Y5_S2` | `KCMSD_Y5` | Sept | Dec |

**Registrations**

| Student | CRN | Programme |
|---|---:|---|
| `R0020934` | 22780 | `KCLDC_Y4` |
| `R0020934` | 23317 | `KCLDC_Y4` |
| `R0004444` | 24248 | `KCMSD_Y5` |

### Default login accounts

All six development accounts use password `123456`. These credentials are for local development and testing only.

| Username | Account | Role |
|---|---|---|
| `L001` | Mary Griffin | `ROLE_LECTURER` |
| `R0004444` | Bill O'Donoghue | `ROLE_USER` |
| `R0020934` | Jean Maguire | `ROLE_USER` |
| `L002` | John Murphy | `ROLE_LECTURER` |
| `L003` | David Johnson | `ROLE_LECTURER` |
| `ADMIN` | Administrator | `ROLE_ADMIN` |

The passwords are stored as the Spring Security-compatible BCrypt `$2a$10$...` hash below:

```text
$2a$10$Gsb.74ftE6ftZQdm/p2rS.bKwGCvpF6ADvabvON1d.AAiu.cff.Eu
```

The hash was generated and its match against `123456` was verified by Spring Security 3.2.5 `BCryptPasswordEncoder`.

Do not reuse these credentials in production. Replace or remove the development accounts before deployment.

### Default test application

The database includes one pending postponement:

- Student: Bill O'Donoghue (`R0004444`)
- Module: `COMP8040`
- Programme: `KCMSD_Y5`
- Assigned lecturer: Mary Griffin (`L001`)
- Status: `False` / pending

Use the accounts to test:

- **Student:** log in as `R0004444` or `R0020934`; view personal applications; submit a module or programme postponement; upload supporting PDF documentation.
- **Lecturer:** log in as `L001`, `L002`, or `L003`; view applications assigned to that lecturer; download authorised documents; approve or reject assigned applications.
- **Administrator:** log in as `ADMIN`; open the administrator dashboard; view all postponements and access administrative management screens.

The application was not launched with the `spring_project` seed accounts. The identical accounts and password hash in `postponement_system_v2` were checked by signing in through the running application; see [Upgrade database: postponement_system_v2](#upgrade-database-postponement_system_v2).

---

<a id="technologies"></a>

## 15. Technologies

| Area | Technology |
|---|---|
| Language/runtime | Java 25 |
| Web framework | Spring MVC 7.1.0 |
| Security | Spring Security 7.2.0 |
| Persistence | JPA (Jakarta Persistence) with Hibernate ORM 7.3 and `EntityManager`-based repositories |
| Transaction management | Spring `JpaTransactionManager` |
| Connection pooling | HikariCP; externally configurable per-instance limits |
| REST / JSON | Spring MVC `@RestController`, Jackson 3, DTO records with Jakarta Validation |
| Real-time notifications | Spring MVC `SseEmitter`, `EventSource`, and `@TransactionalEventListener(AFTER_COMMIT)` |
| Spring configuration | XML-based Root, MVC, and Security configuration |
| View layer | Jakarta JSP / JSTL, Spring view definitions and shared layout |
| Validation | Jakarta Validation 3.1 / Hibernate Validator 9.2.0.Final |
| Local database | Application port 3307: MySQL 5.7; separate MySQL 8.4 installation; Connector/J 9.7.0 |
| Cloud/deployment database | PostgreSQL through `DATABASE_URL`; JDBC driver 42.7.15 |
| Test database | HSQLDB 2.7.4 for integration tests; isolated MySQL 5.7 and 8.4 for selected tests |
| Testing | JUnit 4.13.2, DBUnit 3.5.3, Spring Test DBUnit 1.1.0, Selenium 4.54.0 |
| Servlet and embedded server | Jakarta Servlet 6.1.0; Apache Tomcat 11.0.29 |
| Mail | Jakarta Mail 2.0.5 |
| File upload | Jakarta Servlet multipart handling |
| Logging | SLF4J 2 and Logback |
| Build and deployment | Maven WAR packaging; Heroku Procfile launches the application on embedded Tomcat 11 with Java 25 |

---

<a id="configuration"></a>

## 16. Configuration

<a id="spring-application-context-configuration"></a>

Spring application-context responsibilities are listed in [Configuration Responsibilities](#5-configuration-responsibilities).

### Local environment variables

For an explicitly opted-in local run, place `KEY=value` entries in the ignored `.env` file at the application process's working directory and start the JVM with `-Dpostponement.loadDotEnv=true`. The optional JVM property `-Dpostponement.dotEnvPath=<path>` selects a different file. Existing environment variables and JVM properties take precedence. The file uses Java properties syntax; do not quote values, and escape literal backslashes. A missing or unreadable file fails startup when loading is enabled. Loading is disabled by default, including in tests and on Heroku. Local runs still use local file storage; Google Drive is enabled only on Heroku (`DYNO`). Never run database-mutating tests against production.

<a id="stripe-and-payment-migration"></a>

### Stripe configuration

> **Provisional approach:** Direct Checkout Session verification without webhooks is provisional and has not been verified end to end with Stripe and both supported databases. Do not use it for real payments. The existing [webhook controller](./src/main/java/com/postponementsystem/controllers/StripeWebhookController.java), signature verification in [StripeGatewayImpl](./src/main/java/com/postponementsystem/service/StripeGatewayImpl.java), event processing in [PaymentServiceImpl](./src/main/java/com/postponementsystem/service/PaymentServiceImpl.java), and webhook event entity and tables remain in the source for possible future use. The endpoint is disabled in both environments; retaining this code does not enable webhook processing.

#### Local Stripe Sandbox testing

Set `STRIPE_SECRET_KEY` to a Stripe **test-mode** secret and `APP_BASE_URL` to the local application URL including its context path, for example `http://localhost:8080/PostponementSystem`. Use environment variables or the ignored local `.env` file; never commit secrets. To opt in to `.env`, start the JVM with `-Dpostponement.loadDotEnv=true` and optionally `-Dpostponement.dotEnvPath=<path>`. Values already supplied as environment variables or JVM properties take precedence. If `.env` sets a PostgreSQL `DATABASE_URL` but local MySQL is intended, explicitly clear it with the JVM property `-DDATABASE_URL=` and verify the actual target before applying any schema changes. The test database needs the [payment schema](#payment-schema-for-existing-databases); back up existing data and do not run migrations blindly.

Start the application, sign in as a student, and submit a module or programme application. Choose **Pay now** in the review dialog, or choose **Skip payment and pay later** and then **Pay Now** on My Applications. Stripe Checkout should show EUR 50 or EUR 100 respectively. Complete the Sandbox payment using a test card from [Stripe's testing documentation](https://docs.stripe.com/testing); for example, `4242 4242 4242 4242` with a future expiry and any three-digit CVC. Return to the application and check the payment and application status. No local `STRIPE_WEBHOOK_SECRET`, Stripe CLI, or webhook forwarding is required for the browser-return flow.

The browser supplies only the Checkout Session ID; the server retrieves the session directly from Stripe and verifies that it is complete and paid against the stored attempt and application before recording success. Refreshing the return page is idempotent. Leaving or cancelling Checkout does not prove payment failed: the existing open session is reused, and an expired unpaid session can be replaced. If a browser never returns after payment, selecting **Pay Now** again retrieves and confirms an already-paid, complete session rather than creating another. An incomplete session or failed verification remains unconfirmed; check Stripe and contact an administrator before retrying.

For a lost return, an enabled administrator can choose **Check Stripe status** beside an attempt with a recorded session on the payment details page. The server retrieves and validates that session; this does not create another Checkout or send lecturer email. Review the notification status separately and follow the manual procedure above. If the session ID was never recorded, investigate in Stripe rather than creating another payment blindly. A verified late payment is recorded but does not decide the institutional policy for withdrawn applications.

#### Heroku configuration

Set `STRIPE_SECRET_KEY` and `APP_BASE_URL` (HTTPS, including the context path) as Heroku Config Vars. The same direct Checkout Session retrieval is used with PostgreSQL; neither `STRIPE_WEBHOOK_SECRET` nor a Stripe webhook endpoint is required. `/webhooks/stripe` is disabled in both environments even if a secret is configured. Existing webhook classes and database tables remain for possible future use. Configure and test the deployed application separately; Heroku deployment and production payment processing have not been verified.

`APP_BASE_URL` must not contain credentials, a query, or a fragment. It is required and must use HTTPS when `DYNO` is set.

**Verification limits:** Automated tests use mocked Stripe sessions and HSQLDB; they do not establish external Stripe connectivity or an end-to-end browser payment. Stripe Sandbox checkout, refunds, and the MySQL and PostgreSQL payment workflows require separate verification.

**Outstanding:** Test Stripe test-mode connectivity, programme and module browser payments, refunds, and database-specific concurrency before considering the integration operational. Without webhooks, later asynchronous payment changes, disputes, and refund status changes are not automatically reconciled. Administrators can request a verified refund status check on the payment details page; it does not run automatically. Only one pending or processing refund per payment is allowed. An uncertain refund remains reserved if its Stripe ID cannot be identified; check Stripe and do not blindly retry it. Payment-service authorisation, distinct duplicate partial refund requests, and withdrawal versus checkout need further work. A checkout reservation without a session older than 20 hours is blocked for manual reconciliation because Stripe idempotency keys expire. Checkout/withdrawal races can still result in payment for a withdrawn application. Do not use this implementation for real payments.

The [Airline2026 Stripe implementation](https://github.com/pio-o-connell/Airline2026) was reviewed as a reference: it creates a Checkout Session, redirects the browser, retrieves the session on return, checks for a completed paid session and avoids duplicate bookings. Postponement adapts that pattern to its stored payment attempts. Airline2026 is not evidence that Postponement connects to Stripe.

### Heroku Google Drive storage

Heroku dynos select Google Drive storage automatically and require `DATABASE_URL`; local development continues to use the existing filesystem without Google credentials. Configure these Heroku Config Vars:

| Variable | Purpose |
|---|---|
| `GOOGLE_DRIVE_FOLDER_ID` | ID of the existing Drive folder |
| `GOOGLE_OAUTH_CLIENT_ID` | OAuth client ID |
| `GOOGLE_OAUTH_CLIENT_SECRET` | OAuth client secret |
| `GOOGLE_OAUTH_REFRESH_TOKEN` | Offline refresh token for the shared Google account |

Enable the Drive API, grant the shared account access to the folder, and authorize the OAuth client for the Drive access required by that folder (the `https://www.googleapis.com/auth/drive` scope provides access to an existing shared folder). Client credentials JSON alone does not provide a refresh token: obtain one with offline access for the shared account. Google may expire refresh tokens for external OAuth apps in testing mode after seven days. Keep secrets out of source control and logs; the ignored `assets/oauth` directory is not packaged into the WAR. A missing setting prevents Heroku startup rather than falling back to temporary storage.

The PostgreSQL setup script includes `postponements.Drive_File_ID`. If using a PostgreSQL schema created before this change, add this column before running the application against that schema:

```sql
ALTER TABLE postponements ADD COLUMN Drive_File_ID varchar(255);
```

Google Drive upload and download have not been verified against the real folder. Configure SMTP using the settings below and verify delivery; notification failures are not retried durably.

The optional `PostgresqlCompatibilityTest` and `PostgresqlConcurrencyTest` are intended only for a disposable database initialized with the PostgreSQL setup script above. Set `POSTPONEMENT_POSTGRES_TEST_URL` to its PostgreSQL URL and run `mvn "-Dtest=PostgresqlCompatibilityTest,PostgresqlConcurrencyTest" test`. The compatibility test rolls back its synthetic records. The concurrency test commits uniquely named fixtures to run independent transactions, then attempts to remove those fixtures; a crash or cleanup failure can leave records behind. PostgreSQL identity sequences can advance. Never point either test at a production or shared database.

On an isolated local PostgreSQL 18.1 cluster, `PostgresqlCompatibilityTest` passed, and `PostgresqlConcurrencyTest` passed for competing submissions with differently cased module IDs and for competing decisions. The concurrency test also checked duplicate submissions identified by CRN and by a differently cased programme ID, direct duplicate inserts at `READ COMMITTED` and `REPEATABLE READ`, and restoring a conflicting pending record. These tests do not establish full PostgreSQL compatibility; see the local 100-user HTTP baseline above for separate performance evidence.

The optional `MySQLConcurrencyTest` checks that two repeatable-read MySQL sessions permit only one pending submission for a student. It requires a disposable MySQL URL and is skipped unless `POSTPONEMENT_MYSQL_TEST_URL` is set. Initialize the database with [the MySQL reset script](./seed-data/Postponement-MySQL-MTU-Reset.sql), then run:

```powershell
$env:POSTPONEMENT_MYSQL_TEST_URL="jdbc:mysql://127.0.0.1:3307/postponement_system_v2?user=YOUR_USER&password=YOUR_PASSWORD"
mvn "-Dtest=MySQLConcurrencyTest" test
```

The test inserts and removes a uniquely named student and its test application. Never use this test against a production or shared database. A skipped test does not verify MySQL concurrency; run it against the MySQL version used locally or in deployment.

### SMTP

Configure SMTP outside source control. The application reads these environment variables (or corresponding lower-case properties such as `smtp.host`):

| Variable | Purpose | Default |
|---|---|---|
| `SMTP_HOST` | SMTP server | Empty; configure before sending |
| `SMTP_PORT` | SMTP port | `25` |
| `SMTP_USERNAME` / `SMTP_PASSWORD` | SMTP credentials | Empty |
| `SMTP_AUTH` | SMTP authentication | `false` |
| `SMTP_STARTTLS_ENABLE` | STARTTLS | `false` |
| `SMTP_FROM` | Sender address | Empty; required |
| `SMTP_ADMISSIONS_TO` | Normal admissions recipient | Empty; required outside test mode |
| `SMTP_TEST_MODE` | Route notifications to test recipient | `false` |
| `SMTP_TEST_RECIPIENT` | Test-only recipient override | Empty; required when test mode is enabled |

For an explicitly authorized delivery test, set `SMTP_TEST_MODE=true` and `SMTP_TEST_RECIPIENT=<test-recipient>`, configure a test SMTP account and sender, then submit synthetic data. Unit tests use a recording fake sender and verify the configured recipient; they do not send email. Live SMTP delivery has not been independently verified, and no message was sent as part of these tests.

---

<a id="building-and-running"></a>

## 17. Building and Running

Build the WAR:

```powershell
mvn clean package
```

On Windows, Maven uses `%LOCALAPPDATA%\Postponement\build` instead of the OneDrive `target` directory. The old `target` directory is not removed. On other operating systems the build continues to use `target`. Multiple checkouts on the same Windows account share the local build directory; do not build them concurrently.

The default build excludes browser UI tests through the Maven Surefire configuration.

To build without running tests, use `mvn clean package -DskipTests`.

For the embedded server on Windows, the package phase copies runtime dependencies, including embedded Tomcat, to the local build directory:

```powershell
java -cp "$env:LOCALAPPDATA\Postponement\build\classes;$env:LOCALAPPDATA\Postponement\build\lib\*" com.postponementsystem.controllers.HerokuMain
```

The command is for Windows. Ensure the configured database and document directory are appropriate before starting the application.

The standalone target is Tomcat 11 with Java 25 and `%LOCALAPPDATA%\Postponement\build\PostponementSystem.war` on Windows (`target/PostponementSystem.war` elsewhere). A disposable, test-configured WAR started on an isolated standalone Tomcat 11 instance against isolated MySQL 8.4 and passed selected browser flows. This standalone test is separate from the owner-verified Heroku deployment and does not establish that every production workflow or external integration is verified.

The application is deployed to Heroku, and the project owner has verified the deployment. Its `system.properties` selects Java 25; the `Procfile` launches `HerokuMain`, which starts the current embedded Tomcat 11 configuration, listens on Heroku's `$PORT` (or port `8080` locally), and serves the WAR unpacked during Maven packaging. This deployment verification is not a claim that live Google Drive or SMTP functionality has been independently verified.

---

<a id="testing"></a>

## 18. Testing

<a id="running-the-tests"></a>

### Maven package

```powershell
mvn clean package
```

This performs the default build and excludes browser UI tests.
The normal tests use HSQLDB; selected MySQL and browser validation was run separately against isolated servers and disposable application copies. Standalone browser checks included login, roles, synthetic PDF submission and download, lecturer decisions, and programme creation and deletion. These checks do not establish complete workflow coverage.

Historical Maven test results (after earlier JPA/Hibernate and REST changes; run with `mvn test`):

| Measure | Result |
|---|---:|
| Tests run | 162 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 1 |
| Build | SUCCESS |

A WAR package was produced by earlier builds; `mvn package` was not re-run after the JPA/REST changes. The skipped test is the optional PostgreSQL compatibility test; it is recorded as skipped, not as a passing PostgreSQL integration test.

**Important:** the isolated MySQL 8.4 result below, and every other MySQL/PostgreSQL/Heroku verification described in this document, was obtained with the previous Spring JDBC persistence layer. The JPA/Hibernate layer has been tested only against HSQLDB (and its dialect selection is unit-configured, not exercised against MySQL or PostgreSQL). It must be re-verified against both databases (including `POSTPONEMENT_POSTGRES_TEST_URL` for the PostgreSQL test) before it is relied on in those environments.

The isolated MySQL setup script creates a fresh server data directory and a restricted test account. It refuses to reuse an existing data directory or credentials file. `-MySqlBase` selects the server installation, and `-PropertiesFile` selects a Git-ignored credentials file. It does not configure the normal Maven suite to use MySQL. Never point DBUnit or UI tests at an existing application database: they modify test data.

On a fresh isolated MySQL 8.4.6 instance, Connector/J 9.7 connected and 11 transaction tests passed. The existing schema initially failed on the default MySQL 8.4 setting because `postponements.Module_ID` references a non-unique prefix of the `modules` primary key. For the isolated test only, the schema-creation session used `SET SESSION restrict_fk_on_non_standard_key=OFF`. This is a deprecated MySQL compatibility feature, not a production migration solution; the data model and migration path require review. The repository schema and existing application database were not changed.

### Repository (JPA) integration tests

```powershell
mvn "-Dtest=*JpaRepositoryTest,JpaMappingTest" test
```

Repository integration tests create their in-memory HSQLDB tables from `src/test/resources/test-schema.sql`, and DBUnit loads the test dataset before each test. Examples are `PostponementJpaRepositoryTest` (ported from the former JDBC DAO tests, with two tests removed that exercised a private helper of the old JDBC class) and `JpaMappingTest`, which covers entity associations, identity key generation (HSQLDB identities start at 0), composite keys, archive filtering, exception translation, rollback of a failed or rolled-back transaction, and bulk-update visibility within a transaction. The suite also contains individual unit/smoke tests, such as `HeadlessChromeDriverTest`; those do not establish database transaction behaviour.

### REST API tests

```powershell
mvn -Dtest=RestApiTest test
```

`RestApiTest` runs the real Spring MVC stack, the real Spring Security chain from `spring-security.xml`, the services, the JPA repositories and HSQLDB through MockMvc. It covers: 401 (not a redirect) when unauthenticated, role-based 403s, CSRF enforcement, the full student/lecturer/administrator postponement workflow (create, view, decide, withdraw, archive, restore, reassign, correct), validation errors (`400` with `fieldErrors`), not-found (`404`), conflicts (`409`), and CRUD for students, lecturers, modules and programmes including archive-instead-of-delete.

### Transaction integration tests

```powershell
mvn "-Dtest=*Transaction*Test" test
```

This runs `PostponementTransactionTest`, including:

- `successfulSubmissionAndApprovalCommit`
- `laterSubmissionFailureRollsBackEarlierInsert`
- `statusUpdateFailureRollsBackDecision`
- `duplicateDecisionAndWrongLecturerAreRejected`
- `programmeSubmissionCommitsEveryRecordAndDocument`
- `documentFailureRollsBackProgrammeAndRemovesOnlyNewFiles`
- `invalidRegistrationDoesNotCreateSubmission`
- `assignedLecturerCanRejectAndOptionalReasonIsStored`
- `concurrentDecisionsCannotBothSucceed`

`PostponementControllerTest` covers failure handling and MVC routes; `PostponementDecisionSecurityTest` checks the decision filter chain and CSRF token handling.

### Authentication, authorization, and mail tests

```powershell
mvn "-Dtest=PostponementDecisionSecurityTest,RoleBasedAuthenticationSuccessHandlerTest,MailTest" test
```

`MailTest` verifies sender, recipient, subject, and student/module/programme content using a fake JavaMail sender; it does not verify SMTP connectivity or real delivery. `PostponementDecisionSecurityTest` exercises role routing, role URL restrictions, BCrypt upgrade from a legacy credential, and CSRF behavior.

### Static configuration test

```powershell
mvn "-Dtest=StaticConfigurationTest" test
```

<a id="spring-webapplicationcontext-diagnostic"></a>
<a id="diagnostic-tools"></a>

### Spring application-context diagnostic

```powershell
mvn "-Dtest=WebApplicationContextDiagnosticTest" test
```

The diagnostic creates the real Root context and the conventional `mvc-dispatcher` child context. It verifies bean ownership, context separation, dependency injection, MVC mappings, and transaction proxies. It also prints bean inventories and handler mappings to the test output.

Historical runtime diagnostic results, before the payment components were added (not current bean totals):

| Component/check | Verified result |
|---|---:|
| Root context services | 10 / 10 |
| Root context repositories | 9 / 9 |
| MVC Child context controllers | 12 / 12 |
| Controllers in Root context | 0 |
| Services in Child context | 0 |
| Repositories in Child context | 0 |
| Duplicate application component registrations | 0 |

That historical run reported that the MVC Child inherited infrastructure, services and repositories from the Root, with the expected ownership and proxy checks passing. It does not verify the newly added payment components.

Configuration diagnostics prove configuration and proxy structure. They do not prove successful business transactions or end-to-end browser behaviour.

<a id="spring-configuration-checker"></a>

### Combined configuration checker

```powershell
.\Check-Postponement-Configuration.ps1
```

The checker runs `StaticConfigurationTest` and `WebApplicationContextDiagnosticTest` without starting Tomcat. `PASS` denotes a successful check, `FAIL` a required failure, and `WARNING` an item to review. The script exits nonzero when Maven or a required check fails. Maven writes build output to the local Windows build directory described above, or `target/` on other operating systems; the Root context needs local database configuration or `DATABASE_URL` to initialise. The semester repository has no transactional methods and is reported as a warning rather than a required transaction proxy.

### Selenium UI tests

```powershell
mvn -Pui-tests clean package
```

The `ui-tests` profile runs the existing Selenium classes plus `AsyncApiUiTest` through a suite that starts the application and database for the duration of the browser tests. It uses the embedded Tomcat dependencies and the HSQLDB test dependency already in the project; it does not require an externally deployed Tomcat or a running MySQL server. To run one class: `mvn -Pui-tests "-Dpostponement.ui.only=AsyncApiUiTest" test-compile surefire:test@autonomous-ui-tests`.

To test module submission through the confirmation dialog and the pending-payment page without touching MySQL, use an unused loopback port:

```powershell
mvn -Pui-tests "-Dpostponement.ui.baseUrl=http://127.0.0.1:18769/PostponementSystem" "-Dpostponement.ui.only=SubmissionPaymentUiTest" test-compile surefire:test@autonomous-ui-tests
```

`SubmissionPaymentUiTest` uses isolated HSQLDB and disabled mail, checks that the browser reaches My Applications within 15 seconds, and verifies one pending payment obligation. It does not exercise MySQL, Stripe or a slow SMTP server, so passing it does not rule those out as causes of a stalled submission.

The suite creates an isolated in-memory database from `src/test/resources/test-schema.sql`, starts the web application in embedded Tomcat at `http://localhost:8080/PostponementSystem`, and shuts both down after the suite. DBUnit `CLEAN_INSERT` therefore targets only the test database, not the normal application database. The suite fails explicitly if the configured loopback port is already in use or the application does not become ready.

Requirements are Java 25, Maven 3.9.12, and Google Chrome or Chromium. Selenium Manager obtains a compatible ChromeDriver; no manually downloaded driver is required.

The base URL and browser mode can be overridden:

```powershell
mvn -Pui-tests clean package `
  -Dpostponement.ui.baseUrl=http://localhost:8080/PostponementSystem `
  -Dselenium.headless=true
```

The base URL must use a loopback HTTP address because the suite starts a local server. Set `-Dselenium.headless=false` to show the browser during debugging; headless mode defaults to `true`.

The earlier Selenium execution exercised the six existing browser classes and is retained below as historical context. The autonomous harness starts their prerequisites; it does not itself repair selectors or assertions. The restored tests do not currently capture screenshots automatically.

The six browser classes are excluded from the default Maven build. `HeadlessChromeDriverTest` remains in the normal build.

Execution status (separate from the default Maven package tests above):

- Earlier execution: the autonomous UI suite (`mvn -Pui-tests test-compile surefire:test@autonomous-ui-tests`) ran 32 Selenium tests locally: 32 run, 0 failures, 0 errors, 0 skipped, exit code 0, about 140 s.
- Subsequent Selenium execution: 41 tests run, 38 passed, 3 failed. This is a separate Selenium result; these failures are not part of the default Maven package results, and no cause or resolution is stated here.

Historical context for the earlier 32-test run:

- The tests' navigation and selectors were updated for the redesigned UI (no "Menu Options" menu). Assertions changed: Programme title and modify-list size, the ` | Postponement` title suffix in Lecturer and Student tests, and the Postponement row count (now previous count + 1). The postponement "Download Postponement Form" click was removed and the student ID field is now prefilled and read-only.
- Seven JSPs that depended on jQuery were rewritten in plain JavaScript, and `PostponementJdbcDaoSupport` now requests generated keys on the module-postponement insert, which fixed an HSQLDB failure.
- That earlier run covered the embedded Tomcat + HSQLDB UI-test setup, not MySQL or every production workflow. It was local; no GitHub Actions result exists.

### GitHub Actions

No GitHub Actions validation is claimed in this README.

### Logging

Logback settings are in `src/main/resources/logback.xml` and `src/test/resources/logback-test.xml`. Mail debug output is disabled. A diagnostic result establishes only the checks actually run; the retained pre-refactor image is not a current test result.

---

<a id="security-notes"></a>

## 19. Security

### Authentication and authorisation

Authentication and authorization are separate concerns:

- Authentication verifies the username/password in `users`.
- Authorisation assigns roles from `user_roles`.

The JDBC user-details service reads authorities from `user_roles`. Successful login routes administrators, lecturers, and students to their corresponding dashboards. Legacy plaintext passwords are upgraded to BCrypt after a successful login; existing BCrypt credentials are checked with Spring Security's password encoder.

The default chain requires `ROLE_ADMIN` for `/admin/**`, with explicit student-submission and document-download rules before that catch-all. A separate earlier chain allows lecturer/admin access to decision URLs; the controller/service enforce assigned-lecturer scope, and administrators may oversee decisions. Students can only submit as their own account and view/download their own postponements. Lecturers see pending/processed applications assigned to their account.

CSRF protection is enabled on the security chains. Logout is handled by Spring Security and invalidates the session. State-changing postponement and CRUD routes use protected HTTP methods. Administrators can manage accounts and roles through the user administration interface.

### Security limitations and outstanding work

- Keep database credentials outside source control
- Replace demonstration credentials before production use
- Do not treat current sample credentials as production credentials
- Complete live SMTP delivery verification and provide durable notification status/retry
- Extend audit history and complete MySQL-specific concurrency verification
- Complete broad CRUD and all-role authentication regression coverage
- Consider deeper PDF parsing and malware scanning

The development database passwords are documented in [Database Installation and Default Test Accounts](#database-installation-and-default-test-accounts). These credentials are development-only. SMTP host, credentials, sender, and recipient are environment-configured; no SMTP credentials are embedded in application configuration.

---

## 20. Not Implemented / Out of Scope

The application is intentionally not migrating to a modern SPA architecture. The REST API complements the JSP frontend; it does not replace it.

The following are outside the current implementation scope:

- Spring Boot migration
- Microservices
- A single-page application
- React
- Angular
- Another frontend framework
- REST endpoints for user/role administration, document upload/download, or the module/lecturer assignment screens (these remain JSP-only)
- Token or API-key authentication (the API uses the existing form-login session)

The JSP, Jakarta Tags, Spring MVC, JPA/Hibernate, and embedded WAR architecture are retained; Apache Tiles has been replaced.

---

<a id="rest-api-reference"></a>

## REST API Reference

The application API endpoints below return JSON, require authentication (an unauthenticated call returns `401`), and require the CSRF token (`X-CSRF-TOKEN`, header name and value in the page `<meta name="_csrf_header">` / `<meta name="_csrf">` tags) on `POST`, `PUT` and `DELETE`. Per-record rules vary by service; payment-service authorisation remains incomplete.

The real-time endpoint is `GET /notifications/stream` and uses `text/event-stream` instead of JSON. It requires authentication and is associated with the logged-in username and roles. It sends no database identifiers to users that are not recipients, and it does not require a CSRF token for the GET connection.

| Endpoint | Roles | Purpose |
|---|---|---|
| `GET /api/postponements` (`?archived=true`) | Admin | All postponements |
| `GET /api/postponements/mine` | Student | The student's own applications |
| `GET /api/postponements/pending`, `/processed` | Lecturer, Admin | The lecturer's undecided / decided applications |
| `GET /api/postponements/{id}`, `/{id}/history` | Student (own), assigned Lecturer / coordinator, Admin | One application and its history |
| `POST /api/postponements` | Admin | Create a MODULE (`crn`) or PROGRAMME postponement, routed to the assigned lecturer(s); `201` + `Location` |
| `PUT /api/postponements/{id}/decision` | Assigned Lecturer, Admin | `{"decision":"APPROVED"\|"REJECTED","rejectionReason":"..."}`; a reason is required to reject |
| `PUT /api/postponements/{id}` | Admin | Correct reason and/or status (`PENDING`, `APPROVED`, `REJECTED`, `WITHDRAWN`) with a correction reason |
| `PUT /api/postponements/{id}/lecturer` | Admin | Reassign to another lecturer |
| `POST /api/postponements/{id}/withdrawal` | Student | Withdraw an own pending module application |
| `DELETE /api/postponements/{id}`, `POST /api/postponements/{id}/restore` | Admin | Archive (history preserved) / restore |
| `GET /api/programme-applications/mine`, `/coordinated`, `/{groupId}` | Student, Lecturer (coordinator), Admin | Programme applications with their module records |
| `POST /api/programme-applications/{groupId}/withdrawal`, `PUT .../{groupId}/coordinator` | Student / Admin | Withdraw pending modules / reassign oversight |
| `/api/students`, `/api/lecturers`, `/api/modules/{crn}`, `/api/programmes` | Admin | CRUD (`GET`, `POST`, `PUT`, `DELETE`, `POST .../restore`); deleting a record still referenced by postponements archives it and returns `200 {"archived":true}` instead of `204` |

API status values are `PENDING`, `APPROVED`, `REJECTED` and `WITHDRAWN`; the database keeps its legacy values (`False`, `True`, `Rejected`, `Withdrawn`). Errors have the form `{"timestamp","status","error","message","path","fieldErrors":[{"field","message"}]}`: `400` for invalid input or business-rule violations, `403` for access denied, `404` for a missing record, `409` for state conflicts and integrity violations.

---

<a id="limitations"></a>

## 21. Known Limitations

- Legacy operations outside the postponement and administrator CRUD areas should still be audited for transaction propagation.
- Payment integration is incomplete and is not suitable for real payments. Checkout/refund idempotency, payment gating, authorisation, refund reconciliation, and integration tests need further work; see the [verification report](#architecture-verification-report).
- PDF rollback cleanup is best effort and not crash-safe; SMTP delivery has no durable outbox or retry.
- SSE delivery is transient and has no missed-update replay or notification-history guarantee; a durable notification outbox is not implemented.
- Concurrent submissions have not been verified against PostgreSQL, and no database uniqueness constraint currently enforces the full duplicate-submission rules. Administrative or direct database writes can bypass the student submission checks.
- PostgreSQL concurrency, 100-user load, response-time percentiles and production pool sizing have not been verified.
- Selected application history is recorded and viewable; a comprehensive audit trail is not established.
- Decision authorization is scoped to the assigned lecturer, with administrator oversight.
- User provisioning and role assignment are administrator-only; concurrent last-admin protection requires database-specific verification.
- The README and tests should not be used to claim complete MySQL concurrency verification.
- The Selenium UI suite is a separate profile using an isolated HSQLDB and embedded Tomcat; it does not establish that every workflow or external integration is verified.
- Standalone Tomcat 11 startup was verified with a disposable test-configured WAR; the owner-verified Heroku deployment is separate, and remaining workflows and external integrations may not have been independently verified.
- Connector/J 9.7 release notes specify MySQL 8.0 and later, while the general download page describes broader compatibility; successful isolated tests do not resolve this discrepancy for MySQL 5.7.
- Fresh MySQL 8.4 schema creation fails with its default foreign-key restriction; the tested legacy compatibility setting is deprecated.
- The JPA/Hibernate layer and the REST API have been verified only on HSQLDB. MySQL, PostgreSQL and Heroku behaviour (including Hibernate dialect selection from the JDBC URL and the `Approved` column's case-insensitive comparison on HSQLDB) must be re-verified.
- The asynchronous JavaScript (`postponement-api.js`) has browser tests in `AsyncApiUiTest`, but two of its four tests failed in the last run and were not re-run after fixes; the quick approve/reject and in-place details controls should be treated as unverified in a browser. The existing Selenium classes were not re-run after the JSP changes.
- Entities map the identifier columns as plain attributes with read-only associations, so referential integrity relies on the existing database foreign keys, not on cascades in the entity model.
- `postponements.Drive_File_ID` exists in both fresh database schemas, but `PostponementDocument` maps it separately rather than adding it to `Postponement`; `JpaMappingTest` guards the split mapping. The HSQLDB test schema also contains the column.
---

<a id="project-structure"></a>

## 22. Project Structure

```text
Postponement/
├── pom.xml
├── DatabaseSetup.sql
├── DatabaseSetup-postponement_system_v2.sql
├── add-postponement-decision-details.sql
├── add-password-hash-support.sql
├── Procfile
├── .github/workflows/maven.yml
├── src/
│   ├── main/
│   │   ├── java/com/postponementsystem/
│   │   │   ├── controllers/        # MVC controllers and embedded-Tomcat launcher
│   │   │   │   └── rest/           # REST controllers and JSON error handler
│   │   │   ├── domain/             # Domain classes, which are the JPA entities
│   │   │   ├── dto/                # REST request/response records
│   │   │   ├── exceptions/         # Application exceptions
│   │   │   ├── persistence/        # Repository exception translation
│   │   │   ├── repository/         # DAO interfaces and JPA repository implementations
│   │   │   ├── security/           # Login routing and legacy password migration
│   │   │   └── service/            # Service interfaces and implementations
│   │   ├── resources/
│   │   │   ├── repository-context.xml # Repository and command-line context
│   │   │   ├── databaseEntries.xml     # DBUnit seed data
│   │   │   └── prop.properties        # Local database settings, if configured
│   │   └── webapp/
│   │       ├── resources/          # Public static resources
│   │       └── WEB-INF/
│   │           ├── jsp/            # JSP views, including role dashboards
│   │           ├── uploadedForms/  # Protected generated-name supporting PDFs
│   │           ├── root-context.xml
│   │           ├── mvc-dispatcher-servlet.xml
│   │           ├── spring-security.xml
│   │           └── views.xml       # Spring JSP view definitions; uses the shared JSP layout
│   └── test/
│       ├── java/com/postponementsystem/
│       └── resources/              # Including the HSQLDB test schema
└── target/                         # Maven build output on non-Windows systems; may contain old Windows builds
```

---

<a id="author"></a>

## 23. Author

Pio O'Connell

## Repository

[Postponement on GitHub](https://github.com/pio-o-connell/Postponement)
