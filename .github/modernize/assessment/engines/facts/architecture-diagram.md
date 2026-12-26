# Architecture Diagram

These diagrams summarize the current source, not a verified deployment of the preliminary payment integration. See the [README verification report](../../../../../README.md#architecture-verification-report) for evidence and limitations.

## Application Architecture

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart TD
    subgraph Client["Presentation"]
        Browser1["Browser and JSP pages"]
    end
    subgraph Application["Spring MVC application"]
        Security1["Spring Security filters"]
        Web1["MVC and REST controllers"]
        Service1["Business and payment services"]
        Persistence1["JPA repositories and Hibernate"]
        Pool1["HikariCP DataSource"]
    end
    subgraph Storage["Relational storage"]
        Database1[("MySQL or PostgreSQL")]
    end
    subgraph External["External services"]
        Stripe1["Stripe"]
        Other1["Mail and Google Drive"]
    end
    Browser1 -->|"HTTP"| Security1
    Security1 -->|"dispatch"| Web1
    Web1 -->|"calls"| Service1
    Service1 -->|"persistence"| Persistence1
    Persistence1 -->|"connections"| Pool1
    Pool1 -->|"SQL"| Database1
    Service1 -->|"checkout and refunds"| Stripe1
    Stripe1 -->|"signed webhooks"| Web1
    Service1 -->|"where configured"| Other1
```

### Technology Stack Summary

| Layer | Technology | Version | Purpose |
|---|---|---|---|
| Presentation | JSP, Jakarta Tags, HTML and JavaScript | See [pom.xml](../../../../../pom.xml) | Server-rendered UI, REST calls and SSE |
| Web | Spring MVC and Spring Security | See pom.xml | Request handling and authentication |
| Business | Spring services, Stripe Java SDK | See pom.xml | Application and preliminary payment workflows |
| Persistence | JPA, Hibernate and HikariCP | See pom.xml | ORM, transactions and connection pooling |
| Data | MySQL or PostgreSQL | Deployment-dependent | Relational application and payment records |

### Data Storage & External Services

MySQL is supported for local configuration and PostgreSQL through `DATABASE_URL`. Stripe handles hosted checkout and refunds; webhooks enter the application. Mail and Google Drive are used where configured. The payment migrations and live payment workflows have not been verified against these databases and Stripe end to end.

### Key Architectural Decisions

- One Spring MVC application contains both postponement and payment functionality.
- The MVC child context accesses services and repositories in the Root context.
- JPA repository transactions and database constraints provide selected safeguards, not complete payment concurrency protection.

## Component Relationships

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    subgraph PresentationLayer["MVC child context"]
        cControllers["MVC and REST controllers"]
        cWebhook["StripeWebhookController"]
    end
    subgraph BusinessLayer["Root services"]
        cApplication["PostponementServiceImpl"]
        cPayment["PaymentServiceImpl"]
        cStripe["StripeGatewayImpl"]
    end
    subgraph DataAccessLayer["Root persistence"]
        cApplicationRepo["PostponementJpaRepository"]
        cPaymentRepo["PaymentJpaRepository"]
        cJpa["EntityManager and Hibernate"]
    end
    subgraph Infrastructure["Root infrastructure"]
        cTx["JpaTransactionManager"]
        cPool["HikariCP DataSource"]
    end
    cControllers -->|"calls"| cApplication
    cControllers -->|"calls"| cPayment
    cWebhook -->|"passes event"| cPayment
    cApplication -->|"uses"| cApplicationRepo
    cPayment -->|"uses"| cPaymentRepo
    cPayment -->|"uses"| cStripe
    cApplicationRepo -->|"persists"| cJpa
    cPaymentRepo -->|"persists"| cJpa
    cJpa -->|"connections"| cPool
    cTx -.->|"coordinates transactions"| cJpa
```

### Component Inventory

| Component | Layer | Type | Responsibility |
|---|---|---|---|
| MVC, REST and webhook controllers | MVC child | Controllers | Route requests and delegate |
| `PostponementServiceImpl` | Root | Service | Application submission and decisions |
| `PaymentServiceImpl` | Root | Service | Payment, webhook and refund orchestration |
| `StripeGatewayImpl` | Root | Gateway | Stripe SDK calls and webhook signature verification |
| `PostponementJpaRepository`, `PaymentJpaRepository` | Root | Repositories | JPA persistence and selected locking |
| `JpaTransactionManager`, HikariCP | Root | Infrastructure | Transactions and pooled connections |
