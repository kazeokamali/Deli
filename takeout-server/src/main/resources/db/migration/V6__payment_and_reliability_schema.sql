CREATE TABLE order_submission (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    idempotency_key VARCHAR(64) NOT NULL,
    order_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_order_submission PRIMARY KEY (id),
    CONSTRAINT uk_order_submission_user_key UNIQUE (user_id, idempotency_key),
    CONSTRAINT fk_order_submission_user FOREIGN KEY (user_id)
        REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_order_submission_order FOREIGN KEY (order_id)
        REFERENCES customer_order (id) ON DELETE CASCADE
);

CREATE TABLE payment_order (
    id BIGINT NOT NULL AUTO_INCREMENT,
    payment_number VARCHAR(32) NOT NULL,
    order_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    amount DECIMAL(14, 2) NOT NULL,
    status VARCHAR(16) NOT NULL,
    provider VARCHAR(16) NOT NULL,
    provider_transaction_id VARCHAR(64),
    expires_at TIMESTAMP NOT NULL,
    paid_at TIMESTAMP NULL,
    refunded_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT pk_payment_order PRIMARY KEY (id),
    CONSTRAINT uk_payment_order_number UNIQUE (payment_number),
    CONSTRAINT uk_payment_order_order UNIQUE (order_id),
    CONSTRAINT uk_payment_provider_transaction UNIQUE (provider_transaction_id),
    CONSTRAINT fk_payment_order_order FOREIGN KEY (order_id)
        REFERENCES customer_order (id) ON DELETE CASCADE,
    CONSTRAINT fk_payment_order_user FOREIGN KEY (user_id)
        REFERENCES app_user (id),
    CONSTRAINT ck_payment_order_amount CHECK (amount > 0),
    CONSTRAINT ck_payment_order_status CHECK (status IN (
        'PENDING', 'SUCCESS', 'REFUNDED', 'CLOSED'
    )),
    CONSTRAINT ck_payment_order_provider CHECK (provider IN ('MOCK')),
    CONSTRAINT ck_payment_order_version CHECK (version >= 0)
);

CREATE INDEX idx_order_submission_order ON order_submission (order_id);
CREATE INDEX idx_payment_order_user_created ON payment_order (user_id, created_at);
CREATE INDEX idx_customer_order_timeout ON customer_order (status, created_at, id);
