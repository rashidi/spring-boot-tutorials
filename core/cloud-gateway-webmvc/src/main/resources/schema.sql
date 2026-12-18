CREATE TABLE IF NOT EXISTS gateway_fallback_events (
    id             BIGSERIAL PRIMARY KEY,
    service        VARCHAR(64)              NOT NULL,
    original_path  VARCHAR(255)             NOT NULL,
    correlation_id VARCHAR(64)              NOT NULL,
    reason         VARCHAR(255)             NOT NULL,
    occurred_at    TIMESTAMP WITH TIME ZONE NOT NULL
);
