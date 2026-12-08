# PayPulse — Digital Wallet & Payment Gateway (Spring Boot 3 + MySQL)

End-to-end digital wallet, multi-currency P2P transfer, and merchant payment gateway built with **Java 21**, **Spring Boot 3**, **Spring Data JPA**, **MySQL 8**, **Flyway**, **JWT Security**, **HTML5/CSS3/JS**, and **Docker**.

Designed around fintech & mobile-payments engineering patterns: ACID double-entry ledger, deadlock-safe pessimistic row locking, idempotency keys, OOP Strategy + Adapter patterns, third-party REST API integration, and automated JUnit 5 tests.

---

## Architecture & Design Highlights

- **Layered Architecture:** `Controller -> Service -> Strategy Processor -> Repository -> MySQL`
- **Core Java, OOP & SOLID:**
  - `TransactionProcessor` strategy interface (`TopUpProcessor`, `P2PTransferProcessor`, `MerchantPaymentProcessor`) registered via `EnumMap` (Open/Closed Principle).
  - `AbstractTransactionProcessor` centralizes pessimistic locking, ownership checks, and ledger persistence (DRY).
  - `CurrencyRateClient` interface decouples business logic from `FrankfurterCurrencyRateClient` (Dependency Inversion).
- **SQL & Data Integrity (Flyway `V1__init_schema.sql`):**
  - Normalized 6-table schema: `users`, `wallets`, `transactions`, `ledger_entries`, `merchant_webhooks`, `webhook_deliveries`.
  - Composite indexes (`idx_tx_source_created`, `idx_tx_target_created`, `idx_ledger_wallet_created`), unique constraints (`idempotency_key`, `reference_id`, `wallet_number`), and `CHECK` constraints (`balance >= 0`, `amount > 0`).
  - Deterministic lexical lock ordering (`PESSIMISTIC_WRITE`) on P2P transfers to prevent SQL deadlocks under concurrent load.
  - Multi-table `JOIN FETCH` paginated statements and `GROUP BY` SQL analytics.
- **Third-Party Integrations:**
  - Live FX conversion via **Frankfurter REST API** (`RestClient` with 3s timeout + deterministic fallback rates).
  - Asynchronous post-commit **Merchant Webhook Dispatcher** (`@Async` + `TransactionSynchronization.afterCommit()`) with persistent HTTP audit logs.
- **Web Frontend & API Docs:**
  - Responsive HTML5/CSS3/Vanilla JS dashboard served at `/` (`http://localhost:8080`).
  - Interactive Swagger / OpenAPI UI at `/swagger-ui.html`.

---

## Entity Relationship Diagram

```mermaid
erDiagram
    users ||--o{ wallets : owns
    wallets ||--o{ transactions : source_or_target
    transactions ||--o{ ledger_entries : records
    wallets ||--o{ ledger_entries : tracks
    transactions ||--o{ webhook_deliveries : triggers
    merchant_webhooks ||--o{ webhook_deliveries : receives
```

---

## Quick Start (Docker Compose — App + MySQL 8)

```bash
docker compose up --build
```

Then open:
- Web Dashboard: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health Check: `http://localhost:8080/actuator/health`

---

## Local Run Without Docker (Requires JDK 21, Maven, MySQL 8)

1. Create a MySQL database:
   ```sql
   CREATE DATABASE paypulse_db;
   ```
2. Export DB credentials (Linux/macOS) or set environment variables:
   ```bash
   export MYSQLHOST=localhost
   export MYSQLPORT=3306
   export MYSQLDATABASE=paypulse_db
   export MYSQLUSER=root
   export MYSQLPASSWORD=root
   ```
3. Run tests (uses H2 in MySQL compatibility mode + Flyway):
   ```bash
   mvn test
   ```
4. Start the application:
   ```bash
   mvn spring-boot:run
   ```
5. Run Linux smoke check:
   ```bash
   chmod +x scripts/healthcheck.sh
   ./scripts/healthcheck.sh http://localhost:8080
   ```

---

## Free-Tier Deployment on Railway (Using Antigravity Railway Connector)

1. Push `paypulse-wallet` to a GitHub repository.
2. Create a Railway project from GitHub (`railway.json` & memory-tuned `Dockerfile` are already configured with `-XX:MaxRAMPercentage=75.0` for Railway's 512 MB cap).
3. Add a **MySQL** service in the same Railway project and link `MYSQLHOST`, `MYSQLPORT`, `MYSQLDATABASE`, `MYSQLUSER`, `MYSQLPASSWORD` (and set a strong base64 `JWT_SECRET`).
4. Railway builds the `Dockerfile`, runs Flyway migrations automatically on boot, and exposes your live URL!
