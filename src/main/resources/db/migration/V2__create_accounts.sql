CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    account_number VARCHAR(24) NOT NULL UNIQUE,
    customer_id UUID NOT NULL REFERENCES customers(id),
    balance NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    status VARCHAR(20) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_accounts_balance_nonnegative CHECK (balance >= 0),
    CONSTRAINT ck_accounts_status CHECK (status IN ('ACTIVE', 'BLOCKED', 'CLOSED'))
);

CREATE INDEX ix_accounts_customer_id ON accounts(customer_id);
