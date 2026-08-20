CREATE TABLE audit_events (
    id UUID PRIMARY KEY,
    action VARCHAR(60) NOT NULL,
    actor VARCHAR(64) NOT NULL,
    entity_type VARCHAR(40) NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_audit_events_occurred_at ON audit_events(occurred_at DESC);
