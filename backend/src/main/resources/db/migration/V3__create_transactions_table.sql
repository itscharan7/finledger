CREATE TABLE transactions (
    id                          BIGSERIAL PRIMARY KEY,
    idempotency_key             VARCHAR(255) NOT NULL UNIQUE,
    type                        VARCHAR(20) NOT NULL,
    status                      VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    source_account_id           BIGINT REFERENCES accounts(id),
    destination_account_id      BIGINT REFERENCES accounts(id),
    amount                      NUMERIC(19,4) NOT NULL CHECK (amount > 0),
    currency                    VARCHAR(3) NOT NULL,
    exchange_rate               NUMERIC(19,6),
    reference_transaction_id    BIGINT REFERENCES transactions(id),
    failure_reason              VARCHAR(500),
    created_at                  TIMESTAMP NOT NULL DEFAULT now(),
    completed_at                TIMESTAMP
);

CREATE INDEX idx_transactions_source_account ON transactions(source_account_id);
CREATE INDEX idx_transactions_dest_account ON transactions(destination_account_id);
CREATE INDEX idx_transactions_status ON transactions(status);
CREATE INDEX idx_transactions_idempotency_key ON transactions(idempotency_key);
