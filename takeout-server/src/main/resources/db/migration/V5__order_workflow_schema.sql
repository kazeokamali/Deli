CREATE TABLE customer_order (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_number VARCHAR(32) NOT NULL,
    user_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    payment_status VARCHAR(16) NOT NULL,
    total_amount DECIMAL(14, 2) NOT NULL,
    item_count INT NOT NULL,
    remark VARCHAR(255),
    cancel_reason VARCHAR(255),
    receiver_name VARCHAR(32) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    province VARCHAR(32) NOT NULL,
    city VARCHAR(32) NOT NULL,
    district VARCHAR(32) NOT NULL,
    address_detail VARCHAR(128) NOT NULL,
    paid_at TIMESTAMP NULL,
    accepted_at TIMESTAMP NULL,
    dispatched_at TIMESTAMP NULL,
    completed_at TIMESTAMP NULL,
    cancelled_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT pk_customer_order PRIMARY KEY (id),
    CONSTRAINT uk_customer_order_number UNIQUE (order_number),
    CONSTRAINT fk_customer_order_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT ck_customer_order_status CHECK (status IN (
        'PENDING_PAYMENT',
        'PENDING_ACCEPTANCE',
        'PREPARING',
        'READY_FOR_DELIVERY',
        'DELIVERING',
        'COMPLETED',
        'CANCELLED'
    )),
    CONSTRAINT ck_customer_order_payment CHECK (payment_status IN (
        'UNPAID', 'PAID', 'REFUNDED'
    )),
    CONSTRAINT ck_customer_order_amount CHECK (total_amount > 0),
    CONSTRAINT ck_customer_order_item_count CHECK (item_count > 0),
    CONSTRAINT ck_customer_order_version CHECK (version >= 0)
);

CREATE TABLE order_item (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    item_type VARCHAR(16) NOT NULL,
    item_id BIGINT NOT NULL,
    item_name VARCHAR(64) NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    quantity INT NOT NULL,
    line_amount DECIMAL(12, 2) NOT NULL,
    image_url VARCHAR(512),
    CONSTRAINT pk_order_item PRIMARY KEY (id),
    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id)
        REFERENCES customer_order (id) ON DELETE CASCADE,
    CONSTRAINT ck_order_item_type CHECK (item_type IN ('DISH', 'SET_MEAL')),
    CONSTRAINT ck_order_item_price CHECK (unit_price > 0),
    CONSTRAINT ck_order_item_quantity CHECK (quantity > 0),
    CONSTRAINT ck_order_item_amount CHECK (line_amount > 0)
);

CREATE INDEX idx_customer_order_user_created
    ON customer_order (user_id, created_at);
CREATE INDEX idx_customer_order_status_created
    ON customer_order (status, created_at);
CREATE INDEX idx_order_item_order_id ON order_item (order_id);
