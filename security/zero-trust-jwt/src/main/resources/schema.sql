CREATE TABLE IF NOT EXISTS ledger_accounts (
    id             BIGSERIAL PRIMARY KEY,
    account_number VARCHAR(32)    NOT NULL UNIQUE,
    tenant_id      VARCHAR(50)    NOT NULL,
    owner          VARCHAR(100)   NOT NULL,
    balance        NUMERIC(14, 2) NOT NULL
);

CREATE TABLE IF NOT EXISTS security_audit_events (
    id             BIGSERIAL PRIMARY KEY,
    event_type     VARCHAR(40)              NOT NULL,
    subject        VARCHAR(100)             NOT NULL,
    actor          VARCHAR(100)             NOT NULL,
    tenant         VARCHAR(50)              NOT NULL,
    target_service VARCHAR(64)              NOT NULL,
    correlation_id VARCHAR(64)              NOT NULL,
    detail         VARCHAR(255)             NOT NULL,
    occurred_at    TIMESTAMP WITH TIME ZONE NOT NULL
);
