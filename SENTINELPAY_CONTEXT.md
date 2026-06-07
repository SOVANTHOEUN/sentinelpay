# SentinelPay — Project Context

> Drop this file at the root of your repo. When you open Claude Code in VS Code, it will read this and have full context on what we're building and why.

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
2. **AI scoring via embeddings** — represent a transaction as a vector (amount, merchant category, time-of-day, location delta, behavior), compare in pgvector. Use **dot product** (not cosine) so anomaly *magnitude* is preserved.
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

## First task for Claude Code
Scaffold the multi-module Maven project with `transaction-service` and `scoring-service`, plus a `docker-compose.yml` for PostgreSQL+pgvector, Redis, and Kafka. Then implement Weekend 1–2 scope.
