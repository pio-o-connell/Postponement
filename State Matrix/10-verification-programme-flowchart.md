# 10 - Verification programme flowchart

[Execution register](09-verification-execution-register.md) | [Detailed state matrix](11-verification-state-matrix.md) | [Test coverage](07-test-coverage-analysis.md) | [Findings](08-gap-analysis-report.md)

The [register](09-verification-execution-register.md) is authoritative for current status, actual results, run IDs and history. These diagrams describe a proposed programme, not an execution or a claim that an environment is accessible. The arrows within each pass show the **recommended order**, not mandatory technical dependencies. Independent checks may be automated, batched or safely reordered; an item needing a fixture, permission or policy decision cannot run until that specific prerequisite is satisfied. Do not mark an entire item complete on partial coverage.

## Overall sequence

```mermaid
flowchart TD
    Start["Start or resume: establish actual tested commit"] --> Check{"Prerequisites and authorization available?"}
    Check -- "No" --> Block["Record blocker and next action in run history"]
    Block --> Summary["Produce verification summary from register"]
    Check -- "Yes" --> Pass1["Pass 1: local MySQL, no live Stripe"]
    Pass1 --> Record1["Record actual outcomes, evidence, failures and policy questions"]
    Record1 --> Gate1{"Pass 1 assessed and remaining risks or deferrals explicitly approved?"}
    Gate1 -- "No" --> Resolve1["Resolve blockers or decisions; retest affected checks"]
    Resolve1 --> Decide1{"Safe to continue or retry?"}
    Decide1 -- "Retry" --> Pass1
    Decide1 -- "Stop" --> Summary
    Gate1 -- "Yes" --> Check2{"Stripe test mode and local test environment authorized?"}
    Check2 -- "No" --> Block
    Check2 -- "Yes" --> Pass2["Pass 2: local MySQL and Stripe test mode"]
    Pass2 --> Record2["Record actual outcomes, evidence, failures and policy questions"]
    Record2 --> Gate2{"Pass 2 assessed and remaining risks or deferrals explicitly approved?"}
    Gate2 -- "No" --> Resolve2["Resolve blockers or decisions; retest affected checks"]
    Resolve2 --> Decide2{"Safe to continue or retry?"}
    Decide2 -- "Retry" --> Pass2
    Decide2 -- "Stop" --> Summary
    Gate2 -- "Yes" --> Check3{"Heroku and PostgreSQL access and safe checks authorized?"}
    Check3 -- "No" --> Block
    Check3 -- "Yes" --> Pass3["Pass 3: authorized Heroku and PostgreSQL"]
    Pass3 --> Record3["Record outcomes, failures, decisions and retests"]
    Record3 --> Gate3{"Outstanding failures or blockers?"}
    Gate3 -- "No" --> Summary
    Gate3 -- "Yes" --> Resolve3["Resolve or record outstanding issues"]
    Resolve3 --> Decide3{"Safe and authorized to retest?"}
    Decide3 -- "Yes" --> Pass3
    Decide3 -- "No" --> Summary
```

Progression means the preceding pass has been assessed, its relevant results and unresolved risks recorded, and any deferral explicitly approved; it does **not** convert a blocked or deferred item to `PASS`. Stop with an incomplete summary if authorization, access or a decision is unavailable. Pass 2 additionally needs a dedicated Stripe test environment; Pass 3 needs authorized deployed access and a safe procedure. Retests receive new run IDs as specified by the register. A partial earlier run can be resumed by appending to it; do not overwrite history.

## Pass 1 - local MySQL without live Stripe

Prepare disposable MySQL, synthetic accounts and records, and safe external-service doubles. The payment gate stays active: controlled paid and unpaid records or a gateway double replace a live payment, not the business rule. The order below is a scheduling recommendation; separately prepare the state needed by each item.

```mermaid
flowchart TD
    A01["P1-001: authentication and role boundaries"] --> A02["P1-002: user administration"]
    A02 --> A03["P1-003: programme and module registration"]
    A03 --> A04["P1-004: student application submission"]
    A04 --> A05["P1-005: limits and administrative creation"]
    A05 --> A06["P1-006: student editing and withdrawal"]
    A06 --> A07["P1-007: payment gate without Stripe"]
    A07 --> A08["P1-008: lecturer decisions"]
    A08 --> A09["P1-009: administrative corrections and reassignment"]
    A09 --> A10["P1-010: archive, restore and document access"]
    A10 --> A11["P1-011: duplicate prevention"]
    A11 --> A12["P1-012: concurrent submissions and decisions"]
    A12 --> A13["P1-013: concurrent enrolment and administrators"]
    A13 --> A14["P1-014: core notifications"]
    A14 --> A15["P1-015: MVC and REST consistency"]
    A15 --> A16["P1-016: persistence and history"]
```

## Pass 2 - local MySQL and Stripe test mode

Use the existing Checkout redirect and return/session retrieval design. Local webhooks are not required and must not be enabled as part of this verification. Successful checkout and refund checks require suitable test-mode transactions; a stubbed test or an earlier item alone is not proof of provider behavior.

```mermaid
flowchart TD
    B01["P2-001: checkout initiation"] --> B02["P2-002: successful return and session verification"]
    B02 --> B03["P2-003: cancellation"]
    B03 --> B04["P2-004: retry and uncertainty"]
    B04 --> B05["P2-005: refunds and administrator attribution"]
    B05 --> B06["P2-006: payment-related notifications"]
    B06 --> B07["P2-007: late payment"]
    B07 --> B08["P2-008: payment ownership and identifier case"]
```

## Pass 3 - authorized Heroku and PostgreSQL

Use an authorized deployed environment and safe synthetic records. Concurrency and last-admin mutation checks require isolated deployed staging. Confirm the configured webhook policy; enabling webhooks is a separate design and authorization decision, not a prerequisite for the other checks.

```mermaid
flowchart TD
    C01["P3-001: deployment configuration and migrations"] --> C02["P3-002: PostgreSQL integrity"]
    C02 --> C03["P3-003: deployed core workflows"]
    C03 --> C04["P3-004: deployed concurrency"]
    C04 --> C05["P3-005: deployed payment and refund recovery"]
    C05 --> C06["P3-006: assess webhook policy and configured state"]
    C06 --> Webhook{"Enabled and authorized for safe event tests?"}
    Webhook -- "Yes" --> Event["Verify event handling and recovery"]
    Webhook -- "Disabled by approved policy" --> Disabled["Record configured disabled behavior"]
    Webhook -- "Authorization or policy unresolved" --> Pending["Record blocker or seek decision"]
    Event --> End["Record evidence and summarize"]
    Disabled --> End
    Pending --> End
```

## Execution responsibility and evidence boundaries

The verification operator inspects source and existing tests, identifies automated and missing checks, prepares safe synthetic fixtures, runs applicable tests and authorized local workflows, then records actual results and evidence in the register's append-only history. The user should not be asked to operate each test or supply facts obtainable from the repository. Request only access, authorization or business-rule decisions that the operator cannot establish independently. No MySQL, Tomcat, Stripe or Heroku access is asserted by these plans.

Static inspection is not runtime verification; existing tests are not proof of passing. HSQL does not prove MySQL behavior, and local MySQL does not prove PostgreSQL or Heroku behavior. Stripe test mode is not live payment processing. Policy ambiguity is `BLOCKED` pending a decision, not automatically a failure. Never fabricate results or evidence; use disposable databases for destructive and concurrent tests. See [coverage](07-test-coverage-analysis.md) and [register instructions](09-verification-execution-register.md#purpose-and-operating-rules).
