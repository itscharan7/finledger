# FinLedger

A multi-currency, double-entry ledger and payment reconciliation engine built with Java 21 and Spring Boot 3.3 — modeling the correctness guarantees real payment systems (Stripe, Razorpay, Wise) rely on: idempotent transactions, distributed locking, an append-only audit trail, and automated reconciliation.

This is a placement/interview portfolio project. It is feature-complete for its scope but has known simplifications documented at the bottom — read that section before presenting it as "production-ready."

---

## Why this project exists

Most CRUD-style student projects store an account balance as a single mutable number (`balance = balance + amount`). That silently breaks under concurrency (two simultaneous transfers can corrupt the balance) and under retries (a network hiccup can cause a duplicate charge). FinLedger is built specifically so those two failure modes are **impossible by design**:

- **Double-entry ledger** — every transaction writes two immutable rows (a debit and a credit) that always sum to zero. Balance is never stored as a single editable field; it's derived from the ledger, cached for fast reads, and self-healed nightly by reconciliation.
- **Idempotency keys** — every money-moving request carries a client-generated key. A retried request with the same key returns the original result instead of processing again.
- **Distributed locking (Redisson/Redis)** — concurrent requests touching the same account are serialized, not raced. Two-account transfers always lock in ascending account-ID order to prevent deadlock.
- **Transactional outbox + Kafka** — events are written in the same DB transaction as the ledger rows, so an event is never lost even if the app crashes between committing to Postgres and publishing to Kafka.

## Tech stack

Java 21 · Spring Boot 3.3 · Spring Security + JWT · Spring Data JPA · PostgreSQL · Redis + Redisson · Apache Kafka · Quartz-style `@Scheduled` jobs · Flyway · springdoc-openapi (Swagger) · JUnit 5 + Mockito + Testcontainers · Docker Compose

## Project structure

```
finledger/
├── src/main/java/com/finledger/
│   ├── config/          Spring config: Security, Redis, Kafka, Swagger, Scheduling
│   ├── controller/       REST controllers
│   ├── service/          Interfaces + impl/ (business logic)
│   ├── security/         JWT filter, token util, UserDetails
│   ├── domain/entity/    JPA entities
│   ├── domain/enums/
│   ├── repository/       Spring Data JPA repositories
│   ├── dto/request|response/
│   ├── exception/        Custom exceptions + GlobalExceptionHandler
│   ├── outbox/           OutboxEventPublisher (transactional outbox poller)
│   ├── kafka/consumer/   Kafka listeners
│   └── scheduler/        ReconciliationJob
├── src/main/resources/
│   ├── application.yml, application-docker.yml, application-test.yml
│   └── db/migration/     Flyway SQL migrations (V1..V8)
├── src/test/java/...     Mockito unit tests + Testcontainers integration test
├── Dockerfile
└── docker-compose.yml
```

---

## Running it

Run everything from the repo root (one level up): `docker compose up --build`. See the root README.

Seed admin: `admin@finledger.com` / `Admin@123`. Change it before deploying anywhere real.

---

## Demo script (what to actually show in an interview)

1. **Register two users**, get JWTs (`POST /api/v1/auth/register` ×2).
2. **Create a wallet for each** (`POST /api/v1/accounts`, currency `USD`).
3. **Deposit** ₹500/$500 into wallet A (`POST /api/v1/transactions/deposit`, with an `Idempotency-Key` header).
4. **Transfer** $150 from A to B (`POST /api/v1/transactions/transfer`).
5. **Show the ledger**, not just the balance: `GET /api/v1/accounts/{A}/ledger` — point out the debit row; then B's ledger shows the matching credit row. This is the "double-entry" moment.
6. **Retry the exact same transfer request** with the *same* `Idempotency-Key` — show the response is identical and no second debit appears in the ledger.
7. **Run the concurrency integration test live**:
   ```bash
   mvn test -Dtest=FinLedgerConcurrencyIntegrationTest
   ```
   This fires 10 simultaneous transfer requests against an account that can only afford one of them, and proves exactly one succeeds and the balance never goes negative — the single most convincing thing you can show a backend interviewer.
8. **Trigger reconciliation manually** as admin: `POST /api/v1/admin/reconciliation/run`, then `GET /api/v1/admin/reconciliation/reports`.

---

## API summary

| Method | Endpoint | Auth | Purpose |
|---|---|---|---|
| POST | `/api/v1/auth/register` | Public | Register |
| POST | `/api/v1/auth/login` | Public | Login, get JWT |
| POST | `/api/v1/accounts` | User | Create wallet |
| GET | `/api/v1/accounts` | User | List my accounts (paginated) |
| GET | `/api/v1/accounts/{id}` | Owner/Admin | Account details |
| GET | `/api/v1/accounts/{id}/balance` | Owner/Admin | Current balance |
| GET | `/api/v1/accounts/{id}/ledger` | Owner/Admin | Paginated ledger history |
| POST | `/api/v1/transactions/transfer` | User | Transfer (needs `Idempotency-Key` header) |
| POST | `/api/v1/transactions/deposit` | User | Deposit (needs `Idempotency-Key` header) |
| POST | `/api/v1/transactions/withdraw` | User | Withdraw (needs `Idempotency-Key` header) |
| GET | `/api/v1/transactions/{id}` | User | Transaction detail |
| GET | `/api/v1/transactions` | User | List/filter transactions (paginated) |
| POST | `/api/v1/transactions/{id}/reverse` | **Admin** | Compensating reversal |
| POST | `/api/v1/admin/reconciliation/run` | **Admin** | Manual reconciliation trigger |
| GET | `/api/v1/admin/reconciliation/reports` | **Admin** | Reconciliation history |
| GET | `/api/v1/admin/audit-logs` | **Admin** | Audit trail |

Full interactive docs at `/swagger-ui.html`.

---

## Known simplifications (be upfront about these in interviews — it shows judgment, not weakness)

- **No real FX conversion.** Cross-currency transfers are explicitly rejected rather than silently mishandled; a real implementation would add a conversion step producing two same-currency ledger legs.
- **Outbox poller doesn't use `SELECT ... FOR UPDATE SKIP LOCKED`.** Fine for a single app instance (this project's scope); a multi-instance deployment would need that to avoid two pollers racing to publish the same event.
- **Email is mocked via MailHog**, not a real provider — swap `application.yml` SMTP settings for real credentials to send actual email.
- **No JMeter/k6 load test script included** — the Testcontainers integration test is the correctness proof; if you want a throughput number for your resume, running `k6` against the deployed app is a good next step.
- **JWT secret and admin password are demo values** in `application.yml`/migrations — rotate both before any real deployment.

---

## Resume bullet points (from this exact codebase)

- Designed and built a double-entry ledger and payment reconciliation engine in Java 21/Spring Boot, modeling real fintech transaction integrity (idempotency, atomicity, auditability).
- Implemented idempotency-key enforcement and Redisson-based distributed locking (with deadlock-safe ascending-ID lock ordering) to guarantee exactly-once, race-condition-free money transfers under concurrent load — proven via a Testcontainers integration test firing 10 simultaneous transfer requests.
- Fixed a subtle Spring `@Transactional` self-invocation bug during development by separating lock-orchestration from transactional business logic into distinct beans, ensuring transaction boundaries are actually enforced by the Spring proxy.
- Built an event-driven reconciliation pipeline using the transactional outbox pattern (Kafka) and scheduled jobs to detect and self-heal ledger/cache discrepancies nightly.
- Containerized the full stack (Spring Boot, PostgreSQL, Redis, Kafka, MailHog) with Docker Compose for one-command deployment.
