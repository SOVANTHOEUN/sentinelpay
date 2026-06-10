--liquibase formatted sql

--changeset sentinelpay:001-create-transactions
CREATE TABLE transactions (
    id               UUID            PRIMARY KEY,
    account_id       UUID            NOT NULL,
    amount           NUMERIC(15, 2)  NOT NULL,
    currency         VARCHAR(3)      NOT NULL,
    merchant_id      VARCHAR(64)     NOT NULL,
    merchant_category VARCHAR(32)    NOT NULL,
    channel          VARCHAR(16)     NOT NULL,
    latitude         DOUBLE PRECISION,
    longitude        DOUBLE PRECISION,
    device_id        VARCHAR(64),
    created_at       TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_transactions_account_id ON transactions (account_id);
CREATE INDEX idx_transactions_created_at  ON transactions (created_at DESC);

--rollback DROP TABLE transactions;
