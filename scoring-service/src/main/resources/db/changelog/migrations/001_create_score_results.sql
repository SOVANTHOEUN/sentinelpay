--liquibase formatted sql

--changeset sentinelpay:001-create-score-results
-- transaction_id references transactions.id owned by transaction-service;
-- no FK constraint across service boundaries.
CREATE TABLE score_results (
    transaction_id  UUID            PRIMARY KEY,
    risk_score      NUMERIC(4, 3)   NOT NULL,
    rule_score      NUMERIC(4, 3)   NOT NULL,
    ai_score        NUMERIC(4, 3)   NOT NULL DEFAULT 0.000,
    decision        VARCHAR(8)      NOT NULL,
    reason          TEXT,
    scored_at       TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_score_results_decision   ON score_results (decision);
CREATE INDEX idx_score_results_scored_at  ON score_results (scored_at DESC);

--rollback DROP TABLE score_results;
