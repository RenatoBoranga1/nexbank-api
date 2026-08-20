CREATE TABLE transactions (
    id UUID PRIMARY KEY,
    type VARCHAR(20) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    source_account_id UUID REFERENCES accounts(id),
    target_account_id UUID REFERENCES accounts(id),
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    request_fingerprint VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_transactions_amount_positive CHECK (amount > 0),
    CONSTRAINT ck_transactions_type CHECK (type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER')),
    CONSTRAINT ck_transactions_accounts CHECK (
        (type = 'DEPOSIT' AND source_account_id IS NULL AND target_account_id IS NOT NULL) OR
        (type = 'WITHDRAWAL' AND source_account_id IS NOT NULL AND target_account_id IS NULL) OR
        (type = 'TRANSFER' AND source_account_id IS NOT NULL AND target_account_id IS NOT NULL
            AND source_account_id <> target_account_id)
    )
);

CREATE INDEX ix_transactions_source_account ON transactions(source_account_id);
CREATE INDEX ix_transactions_target_account ON transactions(target_account_id);
CREATE INDEX ix_transactions_created_at ON transactions(created_at DESC);
