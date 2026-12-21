CREATE TABLE IF NOT EXISTS payments (
    id VARCHAR(64) PRIMARY KEY,
    tenant_id VARCHAR(128) NOT NULL,
    agent_id VARCHAR(128),
    merchant VARCHAR(256) NOT NULL,
    amount NUMERIC(19,4) NOT NULL,
    currency CHAR(3) NOT NULL,
    purpose VARCHAR(512),
    idempotency_key VARCHAR(256) NOT NULL,
    mandate_id VARCHAR(128),
    credential TEXT,
    status VARCHAR(32) NOT NULL,
    approval_task_id VARCHAR(64),
    protocol_reference VARCHAR(256),
    failure_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_payments_idempotency_key ON payments (idempotency_key);
CREATE INDEX IF NOT EXISTS idx_payments_tenant ON payments (tenant_id);

CREATE TABLE IF NOT EXISTS approval_tasks (
    id VARCHAR(64) PRIMARY KEY,
    payment_id VARCHAR(64) NOT NULL,
    tenant_id VARCHAR(128) NOT NULL,
    reason TEXT,
    approvers TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(32) NOT NULL,
    decided_by VARCHAR(128),
    comment TEXT,
    decided_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_approval_tasks_status ON approval_tasks (status);
CREATE INDEX IF NOT EXISTS idx_approval_tasks_payment ON approval_tasks (payment_id);

CREATE TABLE IF NOT EXISTS ledger_events (
    sequence BIGINT PRIMARY KEY,
    payment_id VARCHAR(64) NOT NULL,
    tenant_id VARCHAR(128) NOT NULL,
    type VARCHAR(64) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    attributes JSONB NOT NULL DEFAULT '{}'::jsonb,
    previous_hash CHAR(64) NOT NULL,
    hash CHAR(64) NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ledger_events_payment ON ledger_events (payment_id, sequence);
