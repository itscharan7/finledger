CREATE TABLE account_balances (
    account_id          BIGINT PRIMARY KEY REFERENCES accounts(id),
    available_balance   NUMERIC(19,4) NOT NULL DEFAULT 0,
    computed_at          TIMESTAMP NOT NULL DEFAULT now()
);
