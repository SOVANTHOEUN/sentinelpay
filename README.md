# sentinelpay

# SentinelPay — Project Context

## Current implementation state

**Weekend 1–2 is DONE.** The full scaffold compiles and is ready to run.

| Layer                             | Status                                                                                  |
| --------------------------------- | --------------------------------------------------------------------------------------- |
| Build                             | Gradle Groovy DSL — `./gradlew` (wrapper 8.10.2)                                        |
| `common` module                   | `TransactionEvent` + `ScoredEvent` Kafka DTOs                                           |
| `transaction-service` (port 8081) | `POST /transactions` → persist + publish to Kafka                                       |
| `scoring-service` (port 8082)     | Kafka consumer → 6 velocity rules → `GET /transactions/{id}/score`                      |
| Infrastructure                    | `docker-compose.yml`: postgres/pgvector:pg16, redis:7-alpine, bitnami/kafka:3.7 (KRaft) |
| Migrations                        | Liquibase: `transactions` and `score_results` tables                                    |
| Tests                             | Testcontainers-based stubs for context load + velocity unit tests                       |

**Quick start:**

```bash
docker compose up -d
./gradlew :transaction-service:bootRun   # terminal 1 — port 8081
./gradlew :scoring-service:bootRun       # terminal 2 — port 8082
```

**Next:** Weekend 3–4 — Spring AI embedding layer. Add Spring AI dependency, wire embedding model, pgvector dot-product scoring, Spring AI prompt template for natural-language explanations. When the AI layer is wired, flip in `scoring-service/src/main/resources/application.yml`:

```yaml
sentinelpay:
  scoring:
    rule-weight: 0.6 # was 1.0
    ai-weight: 0.4 # was 0.0
```

**Gradle JDK note:** If the build fails with `invalid source release: 21`, Gradle is using the wrong JDK. Add this to `~/.gradle/gradle.properties` (not the project file):

```
org.gradle.java.home=/path/to/jdk-21-or-newer
```

---

## What this is

SentinelPay is an AI-powered transaction risk-scoring and monitoring system. It scores every payment transaction in real time for fraud risk, combining a rule-based velocity engine with AI embedding-based anomaly detection. It is designed to plug into QR/e-wallet payment flows (ABA Pay, Wing, TrueMoney, or any e-wallet API) via a clean REST + event interface.

## Why I'm building it

- **Career positioning for the Cambodian / SEA tech market.** Cambodia's digital payment volume is enormous (~1 billion transactions, ~$272.8B value) with very little local AI-powered fraud infrastructure. Only ~12% of IT professionals in Cambodia have AI experience.
- **Learn by doing.** I'm a backend Java developer (7 yrs) on Spring Boot, microservices, PostgreSQL, Docker, Jenkins, Liquibase. SentinelPay reuses everything I already know and adds exactly one new skill area: Spring AI + embeddings.
- **Portfolio piece on GitHub** to demonstrate AI-capable Java engineering and negotiate a well-positioned salary.

## Architecture (target)

Two microservices connected by Kafka:

1. **transaction-service**
   - Receives transactions via REST (`POST /transactions`)
   - Publishes each transaction to a Kafka topic (`transactions.incoming`)
   - Stores raw transaction history in PostgreSQL

2. **scoring-service**
   - Consumes from `transactions.incoming`
   - Runs the **velocity engine** (Redis sliding window: e.g. "N transactions in M seconds from same account")
   - Runs the **AI scoring layer** (embed transaction → compare against fraud/clean clusters in pgvector via dot-product similarity)
   - Emits a **human-readable explanation** via Spring AI (e.g. "unusual merchant, 3rd transaction in 4 min, outside normal hours")
   - Publishes result to `transactions.scored` and exposes `GET /transactions/{id}/score`

### The three interesting hard parts

1. **Velocity engine** — stateful windowing with Redis / Kafka Streams. Real systems-design challenge.
2. **AI scoring via embeddings** — represent a transaction as a vector (amount, merchant category, time-of-day, location delta, behavior), compare in pgvector. Use **dot product** (not cosine) so anomaly _magnitude_ is preserved.
3. **Explainability** — a 0.87 risk score is useless to a bank. Spring AI + a prompt template turns the score into plain-language reasoning. This feature is what makes it hireable.

## Stack

- Spring Boot 3 (Java 21)
- Spring AI (the one new piece)
- Apache Kafka
- PostgreSQL + pgvector
- Redis (velocity windows)
- Resilience4j (circuit breaker)
- Docker Compose (local infra)
- Liquibase (DB migrations)
- Testcontainers (integration tests)
- Jenkins (CI, later)

## Build plan

### Weekend 1–2 — Core scoring, rules only

- Spin up Docker Compose: PostgreSQL + pgvector, Redis, Kafka
- `transaction-service`: `POST /transactions` → persist + publish to Kafka
- `scoring-service`: consume → rule engine only (velocity, amount threshold, time-of-day)
- Return `risk_score` + `reason` (hardcoded reasons for now)
- Liquibase migrations for transaction + score tables

### Weekend 3–4 — AI layer

- Add Spring AI dependency, wire an embedding model
- Embed each transaction; store known fraud/clean vectors in pgvector
- Dot-product similarity scoring; blend with rule score
- Spring AI prompt template to generate natural-language explanation
- Push to GitHub with a strong README (architecture diagram, run instructions, sample requests)

### Headroom (later)

- Multi-tenant API (each fintech gets its own risk profile)
- Admin dashboard to review flagged transactions
- Could become a real B2B product

## Conventions

- Package by feature, not by layer
- Every service has its own `docker-compose` profile and `application.yml`
- Integration tests with Testcontainers from day one
- Conventional commits

## Transaction data model

The core entity. Sent to `transaction-service`, scored by `scoring-service`.

| Field               | Type          | Notes                                              |
| ------------------- | ------------- | -------------------------------------------------- |
| `id`                | UUID          | Primary key                                        |
| `account_id`        | UUID          | The paying account (indexed — velocity keys on it) |
| `amount`            | NUMERIC(15,2) | Transaction amount                                 |
| `currency`          | VARCHAR(3)    | e.g. USD, KHR                                      |
| `merchant_id`       | VARCHAR(64)   | Merchant identifier                                |
| `merchant_category` | VARCHAR(32)   | e.g. grocery, transfer, gaming, crypto             |
| `channel`           | VARCHAR(16)   | qr, p2p, card, topup                               |
| `latitude`          | DOUBLE        | For location-delta checks                          |
| `longitude`         | DOUBLE        | For location-delta checks                          |
| `device_id`         | VARCHAR(64)   | Optional — device fingerprint                      |
| `created_at`        | TIMESTAMPTZ   | Server-side timestamp                              |

Scoring result (separate table, written by `scoring-service`):

| Field            | Type         | Notes                                  |
| ---------------- | ------------ | -------------------------------------- |
| `transaction_id` | UUID         | FK → transaction.id                    |
| `risk_score`     | NUMERIC(4,3) | 0.000–1.000                            |
| `decision`       | VARCHAR(8)   | ALLOW / REVIEW / BLOCK                 |
| `reason`         | TEXT         | Human-readable explanation (Spring AI) |
| `rule_score`     | NUMERIC(4,3) | Contribution from rule engine          |
| `ai_score`       | NUMERIC(4,3) | Contribution from embedding similarity |
| `scored_at`      | TIMESTAMPTZ  |                                        |

## Velocity rules (the rule engine)

State held in Redis, keyed by `account_id`. Each rule contributes points; final rule_score = capped sum.

| Rule               | Condition                                        | Weight |
| ------------------ | ------------------------------------------------ | ------ |
| Burst frequency    | > 3 transactions in 90 seconds                   | +0.30  |
| Distinct merchants | > 3 distinct merchants in 5 minutes              | +0.25  |
| Amount spike       | amount > 5× account's 30-day average             | +0.25  |
| Off-hours          | transaction between 01:00–05:00 local            | +0.10  |
| Impossible travel  | location delta implies > 500 km/h since last txn | +0.30  |
| High-risk category | category in {crypto, gaming} + new merchant      | +0.20  |

Decision thresholds: `risk_score < 0.4` → ALLOW · `0.4–0.7` → REVIEW · `> 0.7` → BLOCK.
Final `risk_score` = weighted blend of `rule_score` and `ai_score` (start 60/40, tune later).

Redis structures: a sorted set per account (`vel:{account_id}`) with timestamp scores for sliding windows; TTL of 10 min to auto-expire.

## pgvector schema

```sql
CREATE EXTENSION IF NOT EXISTS vector;

-- Reference vectors: labeled known-fraud and known-clean transactions
CREATE TABLE txn_vectors (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    label        VARCHAR(8) NOT NULL,        -- 'fraud' | 'clean'
    embedding    vector(1536) NOT NULL,      -- match your embedding model's dims
    source_txn   UUID,
    created_at   TIMESTAMPTZ DEFAULT now()
);

-- Dot product index (use ip = inner product, NOT cosine — preserves magnitude)
CREATE INDEX ON txn_vectors
    USING hnsw (embedding vector_ip_ops);
```

AI scoring query (find nearest labeled vectors, dot product):

```sql
SELECT label, (embedding <#> :queryVec) AS distance
FROM txn_vectors
ORDER BY embedding <#> :queryVec
LIMIT 10;
```

`<#>` is pgvector's negative inner product. Aggregate the labels of the nearest K → derive `ai_score`.

> Embedding dims (1536) assume OpenAI text-embedding-3-small. If you swap models, change the `vector(N)` dimension to match.

## First task for Claude Code

Scaffold the multi-module Maven project with `transaction-service` and `scoring-service`, plus a `docker-compose.yml` for PostgreSQL+pgvector, Redis, and Kafka. Then implement Weekend 1–2 scope (data model + Liquibase migrations + velocity rule engine; AI layer comes in Weekend 3–4).
