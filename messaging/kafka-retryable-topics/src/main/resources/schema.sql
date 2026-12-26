CREATE TABLE IF NOT EXISTS payments (
    id             BIGSERIAL PRIMARY KEY,
    reference      VARCHAR(64)              NOT NULL UNIQUE,
    amount         NUMERIC(12, 2)           NOT NULL,
    currency       VARCHAR(10)              NOT NULL,
    status         VARCHAR(30)              NOT NULL,
    attempts       INTEGER                  NOT NULL DEFAULT 0,
    failure_reason VARCHAR(500),
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE IF NOT EXISTS dead_letter_entries (
    id             BIGSERIAL PRIMARY KEY,
    payment_id     BIGINT                   NOT NULL REFERENCES payments (id),
    reference      VARCHAR(64)              NOT NULL,
    amount         NUMERIC(12, 2)           NOT NULL,
    currency       VARCHAR(10)              NOT NULL,
    original_topic VARCHAR(120)             NOT NULL,
    exception_type VARCHAR(255)             NOT NULL,
    error_message  VARCHAR(500)             NOT NULL,
    status         VARCHAR(30)              NOT NULL,
    captured_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    replayed_at    TIMESTAMP WITH TIME ZONE
);
