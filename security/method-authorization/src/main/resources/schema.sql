CREATE TABLE IF NOT EXISTS user_accounts (
    id       BIGSERIAL PRIMARY KEY,
    username VARCHAR(50)  NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role     VARCHAR(30)  NOT NULL,
    enabled  BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS employees (
    id         BIGSERIAL PRIMARY KEY,
    username   VARCHAR(50)    NOT NULL UNIQUE,
    full_name  VARCHAR(120)   NOT NULL,
    department VARCHAR(80)    NOT NULL,
    title      VARCHAR(100)   NOT NULL,
    salary     NUMERIC(12, 2) NOT NULL,
    tax_id     VARCHAR(20)    NOT NULL
);

CREATE TABLE IF NOT EXISTS security_audit_events (
    id          BIGSERIAL PRIMARY KEY,
    event_type  VARCHAR(40)              NOT NULL,
    actor       VARCHAR(50)              NOT NULL,
    target      VARCHAR(120)             NOT NULL,
    detail      VARCHAR(255)             NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL
);
