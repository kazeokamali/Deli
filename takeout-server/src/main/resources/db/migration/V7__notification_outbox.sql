CREATE TABLE notification_outbox (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id VARCHAR(36) NOT NULL,
    aggregate_type VARCHAR(32) NOT NULL,
    aggregate_id BIGINT NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    audience VARCHAR(16) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    locked_at TIMESTAMP NULL,
    locked_by VARCHAR(64),
    last_error VARCHAR(512),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMP NULL,
    CONSTRAINT pk_notification_outbox PRIMARY KEY (id),
    CONSTRAINT uk_notification_outbox_event_id UNIQUE (event_id),
    CONSTRAINT ck_notification_outbox_status CHECK (status IN (
        'PENDING', 'PROCESSING', 'PUBLISHED', 'DEAD'
    )),
    CONSTRAINT ck_notification_outbox_audience CHECK (audience IN (
        'ADMIN', 'USER', 'BOTH'
    )),
    CONSTRAINT ck_notification_outbox_attempt_count CHECK (attempt_count >= 0)
);

CREATE INDEX idx_notification_outbox_dispatch
    ON notification_outbox (status, next_attempt_at, locked_at, id);
CREATE INDEX idx_notification_outbox_aggregate
    ON notification_outbox (aggregate_type, aggregate_id, created_at);
