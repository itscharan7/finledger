# FinLedger (full stack)

A digital-wallet backend built the way real payment systems are: a double-entry ledger, idempotent requests, distributed locking, a transactional outbox into Kafka, and nightly reconciliation. Includes a React frontend.

```
finledger-fullstack/
├── backend/             Java 21, Spring Boot 3.3, PostgreSQL, Redis, Kafka
├── frontend/            React 18, Vite, Tailwind
└── docker-compose.yml   starts everything
```

## Run it (one command)

You only need Docker Desktop running. From this folder:

```bash
docker compose up --build
```

The first build takes a few minutes (it downloads images and compiles both apps). Then open:

| What | URL |
|---|---|
| Web app | http://localhost:3000 |
| Swagger (API docs) | http://localhost:8080/swagger-ui.html |
| Health check | http://localhost:8080/actuator/health  (should say `UP`) |
| Fake inbox (receipts) | http://localhost:8025 |

Seeded admin: `admin@finledger.com` / `Admin@123`

### Stopping and restarting

```bash
docker compose down            # stop everything (keeps your data)
docker compose down -v         # stop and wipe the database too
docker compose up -d --build app   # rebuild only the backend after code changes
```

Prefer `down` over Ctrl+C. It stops Kafka and Zookeeper together, which avoids stale-session errors on the next start.

## Try it in the web app

1. Register two users (use a private window for the second one).
2. On each dashboard, create a wallet. Note the wallet number shown on the dashboard.
3. Deposit into the first wallet.
4. **Move money**: enter the second wallet's number and send.
5. Click **Retry last request**. Same key, same transaction, money moves once.
6. Open **Ledger** to see the matching debit and credit rows.
7. Sign in as admin, open **Admin**, and click **Run now** for a reconciliation report.

## Frontend development mode (optional)

If you want hot-reload while editing the UI, run the backend with Docker and the frontend with Node:

```bash
docker compose up -d --build postgres redis zookeeper kafka mailhog app
cd frontend
npm install
npm run dev          # http://localhost:5173
```

## Run the concurrency proof

```bash
cd backend
mvn test -Dtest=FinLedgerConcurrencyIntegrationTest
```

Needs Maven and Docker. It fires 10 simultaneous transfers at an account that can afford only one and asserts exactly one succeeds.

## Fixes included in this version

| Problem | Fix |
|---|---|
| App tried `localhost:9092` for Kafka inside Docker | `application-docker.yml` now uses `kafka:29092`, the listener meant for other containers |
| App started before Kafka was ready | Kafka healthcheck; app waits for `service_healthy` |
| Kafka crashed on start with `NodeExistsException` (stale Zookeeper session) | `restart: on-failure` on Kafka, so it retries after the old session expires |
| Swagger page returned 403 | `/swagger-ui.html` added to the public endpoints in `SecurityConfig` |
| `/actuator/health` reported DOWN when MailHog wasn't running | MailHog added to the app's dependencies; mail no longer counts toward overall health |
| `version:` warning from Docker Compose | Removed |

## Notes on the design

- Balances are never stored as an editable number. They are derived from append-only ledger entries, with a cached copy that reconciliation verifies and repairs.
- Locks are taken in ascending account-ID order so two opposite transfers can't deadlock.
- Transfers between different currencies are rejected rather than silently mishandled. FX conversion is out of scope.
- The demo admin password and JWT secret are for local use only. Change both before any real deployment.

See `backend/README.md` for the full API table and resume bullet points.
