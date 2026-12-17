CREATE TABLE IF NOT EXISTS documents (
    id           BIGSERIAL PRIMARY KEY,
    title        VARCHAR(120)             NOT NULL,
    content_type VARCHAR(100)             NOT NULL,
    s3_bucket    VARCHAR(63)              NOT NULL,
    s3_key       VARCHAR(255)             NOT NULL UNIQUE,
    etag         VARCHAR(128)             NOT NULL,
    size_bytes   BIGINT                   NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL
);
