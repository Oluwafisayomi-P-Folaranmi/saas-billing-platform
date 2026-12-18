# SaaS Billing Platform — Multi-Tenant Subscription Billing Engine (Java / Spring Boot)

![Java](https://img.shields.io/badge/Java-21-red?style=flat-square)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-6DB33F?style=flat-square)
![Messaging](https://img.shields.io/badge/Messaging-RabbitMQ-FF6600?style=flat-square)
![Database](https://img.shields.io/badge/Database-PostgreSQL-336791?style=flat-square)
![Architecture](https://img.shields.io/badge/Architecture-Microservices-blueviolet?style=flat-square)
![Domain](https://img.shields.io/badge/Domain-Billing%20%2F%20Subscriptions-informational?style=flat-square)

> Every SaaS product eventually has to solve the same unglamorous problem: get paid, on time, every cycle, without losing money or customers when a card gets declined. Most of the interesting engineering in a billing system is not the happy path — it's everything that happens after.

A **multi-tenant subscription billing platform** built as five independently deployable Spring Boot services. It takes a tenant from sign-up to a running subscription, generates invoices, drives them through a pluggable payment gateway, and keeps the subscription's status honest through renewals, failed payments, dunning, grace periods, mid-cycle plan changes, and cancellation — the full lifecycle a real SaaS billing product has to handle, not just the "charge the card" step.

---

## Why this matters

Billing is the one part of a SaaS product that is not allowed to be "mostly correct." An e-commerce recommendation that's occasionally wrong is a bad UX; a billing system that occasionally double-charges a customer, silently drops a failed payment, or leaves a cancelled tenant with access is a support incident, a chargeback, or a compliance problem.

The failure modes this project is designed around are the ones that actually take down billing systems in production:

- **The dual-write problem.** A service updates its database and then tries to publish an event about it. If the process crashes between the two, the database says one thing and the rest of the system never finds out. This platform solves it with the **transactional outbox pattern** on every service that publishes events, so the state change and the event commit together or not at all.
- **Payments fail, and they fail in different ways.** A declined card is a business outcome; a payment gateway timing out is a technical one. Treating them the same either retries something that will never succeed, or gives up on something that would have worked on the next attempt. This platform tells them apart and routes each down the correct path.
- **"At-least-once" delivery means duplicates will happen.** A message queue guarantees a message arrives at least once, not exactly once. Every consumer here is written to be safely re-run with the same event.
- **Revenue leaks at the edges, not in the main flow.** Mid-cycle upgrades/downgrades, grace periods after a failed renewal, and giving up after N failed attempts are where naive billing implementations quietly lose (or overcharge) money. This project implements proration, grace-window access, and capped dunning explicitly rather than leaving them as follow-up work.

## What this project does

- **Onboards tenants and users** with tenant-scoped accounts, roles (`ADMIN` / `MEMBER`), and JWT-based authentication.
- **Defines billing plans** (name, price, billing cycle) and lets a tenant subscribe to one.
- **Creates a subscription** and automatically generates the first invoice by publishing a domain event that billing-service picks up — no direct service-to-service call for something that should be decoupled.
- **Drives every invoice through a payment gateway abstraction**, currently backed by an in-process mock gateway that can simulate success, decline, or a technical outage on demand.
- **Activates subscriptions on payment success** and opens a real billing period (`currentPeriodStart` → `currentPeriodEnd`) that the rest of the platform treats as the single source of truth for access.
- **Handles failed renewals with dunning**: a failed payment moves a subscription to `PAST_DUE`, grants a grace-period of continued access, retries on a schedule, and cancels automatically after a configurable number of failed attempts.
- **Renews subscriptions automatically** on a scheduled sweep that bills *ahead* of the period end, so a healthy subscription never has a gap in access.
- **Prorates mid-cycle plan changes** (upgrade or downgrade) the way Stripe does by default: the plan switches immediately, and the prorated difference is settled on the next invoice.
- **Supports both cancellation modes** — cancel-at-period-end (default, keeps access the tenant already paid for) and immediate cancellation.
- **Exposes a single access-check endpoint** (`GET /api/subscriptions/{id}/access`) that any future product surface (a frontend, an entitlement middleware, an internal service) can call to answer "does this tenant get in right now?"

## On what principles this is built

| Principle | Where it shows up |
|---|---|
| **Transactional outbox over dual writes** | Every publish is really "write a row to `outbox_events` in the same DB transaction as the business change." A scheduled `OutboxRelay` drains unpublished rows to RabbitMQ. The business change and the announcement of it can never disagree. |
| **Choreography over orchestration** | There is no central "saga coordinator" telling services what to do. `subscription-service` announces "a subscription was created," `billing-service` reacts by invoicing, `payment-service` reacts by charging, `subscription-service` reacts to the payment outcome. Each service owns one reaction and one database. |
| **Idempotent consumers** | Because delivery is at-least-once, every state-changing consumer is keyed so a replayed event is a safe no-op — payments key on `invoiceId`, subscription activation keys on `lastPaidInvoiceId`, dunning keys on `lastFailedInvoiceId`. |
| **Ports and adapters for the payment gateway** | `PaymentGateway` is a one-method interface. `MockPaymentGateway` is the only adapter today; a Stripe or Razorpay adapter is a new class selected by a config flag (`payment.gateway=stripe`), not a rewrite of `PaymentService`. |
| **Explicit failure classification** | A business decline (`DECLINED`) and a technical failure (a thrown `PaymentGatewayException`) are handled by different code paths — one records a terminal failure immediately, the other goes through bounded in-process retries and then a dead-letter queue before it's treated as failed. |
| **Bounded retry, then dead-letter, then signal back** | Failed invoice messages get 3 retries with fixed backoff, then land in a DLQ for operator inspection — and a custom recoverer also tells `payment-service` to record the failure, so a persistent outage still feeds the same dunning counter as a card decline instead of silently disappearing. |
| **Bill-ahead renewal, anti-drift periods** | The renewal sweep re-bills a subscription *before* its period actually ends (a configurable lead time), and a renewed period starts exactly when the old one ended — not at the wall-clock time the sweep happened — so a billing anniversary never creeps later cycle over cycle. |
| **Multi-tenancy as a first-class relationship** | Every `User` belongs to a `Tenant`; every `Subscription` is scoped to a `tenantId`. Role-based access (`ADMIN` vs `MEMBER`) is enforced at the security-filter-chain level, not sprinkled through controllers. |

## Architecture

Five Maven modules, one shared library, one message broker, one database per service (database-per-service — no service reaches into another's tables).

```mermaid
flowchart LR
    subgraph Client
        C[API caller]
    end

    subgraph US["user-service :8081"]
        USdb[(user_db)]
    end

    subgraph SS["subscription-service"]
        SSdb[(subscription_db)]
    end

    subgraph BS["billing-service :8082"]
        BSdb[(billingdb)]
    end

    subgraph PS["payment-service :8083"]
        PSdb[(payment_db)]
        GW[["PaymentGateway port\n(Mock today, Stripe/Razorpay later)"]]
    end

    MQ{{"RabbitMQ\nbilling.exchange (topic)"}}

    C -- "login / tenant / user mgmt" --> US
    C -- "create subscription, change plan, cancel" --> SS
    SS -- "REST: GET /api/plans/{id}" --> BS
    SS -- "outbox → subscription.created" --> MQ
    MQ -- "subscription.created" --> BS
    BS -- "outbox → invoice.created" --> MQ
    MQ -- "invoice.created (retry + DLQ)" --> PS
    PS --> GW
    PS -- "outbox → payment.succeeded / payment.failed" --> MQ
    MQ -- "payment.succeeded / payment.failed" --> SS

    US -.-> USdb
    SS -.-> SSdb
    BS -.-> BSdb
    PS -.-> PSdb
```

**No service calls another service's write path directly.** The one exception is deliberately synchronous: `subscription-service` calls `GET /api/plans/{id}` on `billing-service` to read plan pricing before creating a subscription, because that decision needs the current price *now*. Every state transition that follows is event-driven.

### Billing lifecycle

```mermaid
stateDiagram-v2
    [*] --> PENDING: subscribe
    PENDING --> ACTIVE: payment succeeds
    ACTIVE --> ACTIVE: renewal succeeds
    ACTIVE --> PAST_DUE: renewal payment fails
    PAST_DUE --> ACTIVE: retry succeeds
    PAST_DUE --> CANCELLED: max dunning attempts reached
    ACTIVE --> CANCELLED: immediate cancel
    PAST_DUE --> CANCELLED: immediate cancel
    ACTIVE --> EXPIRED: cancel-at-period-end reaches period end
    CANCELLED --> [*]
    EXPIRED --> [*]
```

While `PAST_DUE`, a subscription keeps access for a **3-day grace window** past `currentPeriodEnd` (see `SubscriptionService.checkAccess`) — a failed renewal doesn't lock a paying customer out on attempt one.

## Services

| Service | Port | Owns | Responsibility |
|---|---|---|---|
| **user-service** | `8081` | `user_db` | Tenant and user management, BCrypt password hashing, JWT issuance and validation, role-based route security. |
| **billing-service** | `8082` | `billingdb` | Plan catalog (`/api/plans`), invoice generation. Listens for `subscription.created`, reacts by creating an invoice and outboxing `invoice.created`. |
| **payment-service** | `8083` | `payment_db` | Consumes `invoice.created`, drives the payment through the `PaymentGateway` port, records the transaction, outboxes `payment.succeeded` / `payment.failed`. Owns the DLQ and the technical-failure-to-dunning bridge. |
| **subscription-service** | `8084`* | `subscription_db` | The lifecycle owner: create, activate, renew, prorate, cancel, resume, and the single access-check endpoint. Runs the renewal sweep and the dunning state machine. |
| **common-lib** | — | — | Shared domain event classes (`InvoiceCreatedEvent`, `PaymentSucceededEvent`, `PaymentFailedEvent`, `SubscriptionCreatedEvent`, `SubscriptionActivatedEvent`, `SubscriptionCancelledEvent`) used as the message contract across services. |

*`subscription-service` doesn't ship a committed port — see [Configuration](#2-configuration) below for why, and the value to set.

## Domain events

All events travel on a single topic exchange, `billing.exchange`, keyed by routing key. This is the actual contract between services — no service imports another service's internal classes, only `common-lib`'s event DTOs.

| Routing key | Published by | Consumed by | Meaning |
|---|---|---|---|
| `subscription.created` | subscription-service | billing-service | A subscription needs its next invoice (first activation or a renewal). |
| `invoice.created` | billing-service | payment-service | An invoice is ready to be charged. Delivered with 3× retry + DLQ on failure. |
| `payment.succeeded` | payment-service | subscription-service | The charge went through — activate or renew the subscription. |
| `payment.failed` | payment-service | subscription-service | The charge did not go through (decline or exhausted technical retries) — start or continue dunning. |
| `subscription.activated` | subscription-service | *(reserved)* | A subscription became `ACTIVE`. Not yet consumed by anything — the intended hook for a future entitlement/notification service. |
| `subscription.cancelled` | subscription-service | *(reserved)* | Access has actually ended (immediate cancel, period-end expiry, or dunning give-up). Same status as above: emitted, not yet consumed. |

## Getting started

### Prerequisites

- **Java 21**
- **Maven 3.9+**
- **PostgreSQL** (one database per service — see below)
- **RabbitMQ** (default `guest`/`guest` on `localhost:5672` works out of the box)

### 1. Create the databases

```sql
CREATE DATABASE user_db;
CREATE DATABASE billingdb;
CREATE DATABASE payment_db;
CREATE DATABASE subscription_db;
```

`ddl-auto: update` is set on every service, so Hibernate creates and evolves tables on startup — no manual schema/migration step for local development.

### 2. Configuration

`application.yml` / `application.properties` are **deliberately gitignored** in this repo (see `.gitignore`) so local credentials never get committed. `user-service`, `billing-service`, and `payment-service` ship a working local config anyway (already present under each `src/main/resources`); **`subscription-service` does not ship one and you need to create it yourself** before it will start, since it needs a database, RabbitMQ, and the URL of `billing-service`.

Create `subscription-service/src/main/resources/application.yml`:

```yaml
server:
  port: 8084

spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/subscription_db
    username: postgres
    password: postgres
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: true

  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest

# Where billing-service is reachable, for the plan-price lookup on subscribe.
billing:
  service:
    url: http://localhost:8082

  # Renewal sweep — how far ahead of period-end to re-bill, and how often the
  # scheduler ticks. Defaults shown; override only if you need to.
  renewal:
    interval-ms: 30000
    lead-time-seconds: 15

  # Dunning — retry spacing and how many failures before giving up.
  dunning:
    retry-interval-seconds: 45
    max-attempts: 3
```

Every service's outbox relay interval is also overridable (`outbox.relay.interval-ms`, default `2000`) if you want events to drain faster or slower during local testing.

### 3. Build

From the repository root (the multi-module Maven reactor builds `common-lib` first, since every service depends on it):

```bash
mvn clean install
```

### 4. Run each service

In four separate terminals, from the repo root:

```bash
mvn spring-boot:run -pl user-service
mvn spring-boot:run -pl billing-service
mvn spring-boot:run -pl payment-service
mvn spring-boot:run -pl subscription-service
```

Or run the packaged jars directly after `mvn clean install`:

```bash
java -jar user-service/target/user-service-1.0.0.jar
java -jar billing-service/target/billing-service-1.0.0.jar
java -jar payment-service/target/payment-service-1.0.0.jar
java -jar subscription-service/target/subscription-service-1.0.0.jar
```

A `Dockerfile` is provided for `payment-service` as a reference for containerizing the rest; there is currently no `docker-compose.yml` wiring Postgres/RabbitMQ/all four services together — see [Roadmap](#roadmap--known-limitations).

### 5. Smoke-test the full flow

```bash
# 1. Create a tenant
curl -X POST localhost:8081/api/tenants \
  -H "Content-Type: application/json" \
  -d '{"name":"Acme Inc","domain":"acme.com"}'

# 2. Create an admin user for that tenant (use the tenantId from step 1)
curl -X POST localhost:8081/api/users/admin \
  -H "Content-Type: application/json" \
  -d '{"tenantId":"<tenant-id>","email":"admin@acme.com","password":"secret123"}'

# 3. Log in to get a JWT
curl -X POST localhost:8081/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@acme.com","password":"secret123"}'

# 4. Create a plan (try billingCycle "MINUTELY" locally to watch renewals fire fast)
curl -X POST localhost:8082/api/plans \
  -H "Content-Type: application/json" \
  -d '{"name":"Pro","price":49.99,"billingCycle":"MONTHLY"}'

# 5. Subscribe the tenant to the plan (use tenantId, userId, planId from above)
curl -X POST localhost:8084/api/subscriptions \
  -H "Content-Type: application/json" \
  -d '{"tenantId":"<tenant-id>","userId":"<user-id>","planId":"<plan-id>"}'

# 6. Watch the logs: subscription.created → invoice.created → payment (mock, succeeds
#    by default) → payment.succeeded → subscription flips PENDING → ACTIVE

# 7. Check access at any time
curl localhost:8084/api/subscriptions/<subscription-id>/access
```

To see the failure path, set `payment.gateway.mock.mode` to `decline` (terminal, moves straight to dunning) or `error` (technical, goes through the retry/DLQ path first) in `payment-service`'s config and repeat step 5 with a new subscription.

## Project structure

```
saas-billing-platform/
├── pom.xml                     # Reactor pom — declares the 5 modules
├── common-lib/                 # Shared domain events (the cross-service contract)
│   └── .../common/event/
├── user-service/                # :8081  Auth, tenants, users, JWT
│   └── .../user/{controller,service,security,entity,repository,...}
├── billing-service/              # :8082  Plans, invoices
│   └── .../billing/{controller,service,messaging,outbox,entity,...}
├── payment-service/               # :8083  Payment gateway port + adapter, DLQ/dunning bridge
│   └── .../payment/{controller,service,gateway,messaging,outbox,entity,...}
└── subscription-service/           # :8084* Lifecycle, renewal sweep, proration, dunning
    └── .../subscription/{controller,service,scheduler,messaging,outbox,entity,...}
```

Each service follows the same internal layering: `controller` → `service` → `repository`, with `entity` (JPA), `dto` (request/response), `mapper` (entity ↔ DTO), `messaging` (RabbitMQ listeners/publishers), and `outbox` (transactional outbox) as consistent sibling packages.

## API reference (quick index)

| Method & path | Service | Purpose |
|---|---|---|
| `POST /api/tenants` | user-service | Create a tenant |
| `POST /api/users/admin` | user-service | Create an admin user for a tenant |
| `POST /api/auth/login` | user-service | Authenticate, receive a JWT |
| `POST /api/plans` | billing-service | Create a billing plan |
| `GET /api/plans` / `GET /api/plans/{id}` | billing-service | List / fetch plans |
| `POST /api/invoices` | billing-service | Create an invoice directly (also triggered automatically by events) |
| `GET /api/invoices/user/{userId}` | billing-service | List a user's invoices |
| `POST /api/payments` | payment-service | Create a payment record directly |
| `GET /api/payments/invoice/{invoiceId}` / `GET /api/payments/user/{userId}` | payment-service | Look up payment transactions |
| `POST /api/subscriptions` | subscription-service | Create a subscription (kicks off first invoice) |
| `GET /api/subscriptions/{id}` / `GET /api/subscriptions/tenant/{tenantId}` | subscription-service | Fetch subscription(s) |
| `GET /api/subscriptions/{id}/access` | subscription-service | The entitlement check — does this tenant have access right now? |
| `POST /api/subscriptions/{id}/change-plan` | subscription-service | Prorated mid-cycle plan change |
| `POST /api/subscriptions/{id}/cancel?immediate=` | subscription-service | Cancel (default: at period end) |
| `POST /api/subscriptions/{id}/resume` | subscription-service | Undo a scheduled cancellation |

## Roadmap / known limitations

Being upfront about the current state, in the spirit of the rest of this README:

- **Payment gateway is a mock.** `MockPaymentGateway` simulates success/decline/technical-error on command; a real Stripe or Razorpay adapter is the natural next piece, and the `PaymentGateway` interface is already shaped for it (`REQUIRES_CONFIRMATION` exists for a hosted-checkout / webhook flow).
- **No `docker-compose.yml` yet.** Only `payment-service` has a `Dockerfile`; wiring all four services plus Postgres and RabbitMQ into one compose file (and giving each service its own Dockerfile) is the fastest win for a true one-command local setup.
- **`subscription-service` ships without a committed config file**, by design of the `.gitignore` — see [Configuration](#2-configuration) for the file to create.
- **`subscription.activated` and `subscription.cancelled` are published but not yet consumed anywhere** — they're the designed hook point for a future entitlement cache, notification/email service, or analytics pipeline.
- **No automated test suite yet** (`src/test` is currently empty in every module) — the idempotency and lifecycle logic in `SubscriptionService` and `PaymentService` in particular is well suited to unit tests, given how explicitly the edge cases are already reasoned about in code comments.
- **JWT validation exists in `user-service` only.** Downstream services currently trust the caller; an API gateway or a shared filter validating the JWT (and forwarding tenant/user context) is the natural next step before this is exposed outside a trusted network.
- **Currency is hardcoded to `USD`** at subscription-create time — multi-currency would mean carrying currency through the plan and proration math.

## License

MIT — see [`LICENSE`](./LICENSE).
