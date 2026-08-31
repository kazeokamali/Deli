CREATE TABLE app_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(32) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(32) NOT NULL,
    enabled TINYINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_app_user PRIMARY KEY (id),
    CONSTRAINT uk_app_user_username UNIQUE (username),
    CONSTRAINT ck_app_user_enabled CHECK (enabled IN (0, 1))
);

CREATE TABLE user_address (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    label VARCHAR(16),
    receiver_name VARCHAR(32) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    province VARCHAR(32) NOT NULL,
    city VARCHAR(32) NOT NULL,
    district VARCHAR(32) NOT NULL,
    detail VARCHAR(128) NOT NULL,
    is_default TINYINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_user_address PRIMARY KEY (id),
    CONSTRAINT fk_user_address_user FOREIGN KEY (user_id)
        REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_address_default CHECK (is_default IN (0, 1))
);

CREATE TABLE cart_item (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    item_type VARCHAR(16) NOT NULL,
    item_id BIGINT NOT NULL,
    item_name VARCHAR(64) NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    image_url VARCHAR(512),
    quantity INT NOT NULL,
    selected TINYINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_cart_item PRIMARY KEY (id),
    CONSTRAINT uk_cart_user_item UNIQUE (user_id, item_type, item_id),
    CONSTRAINT fk_cart_item_user FOREIGN KEY (user_id)
        REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT ck_cart_item_type CHECK (item_type IN ('DISH', 'SET_MEAL')),
    CONSTRAINT ck_cart_item_price CHECK (unit_price > 0),
    CONSTRAINT ck_cart_item_quantity CHECK (quantity BETWEEN 1 AND 99),
    CONSTRAINT ck_cart_item_selected CHECK (selected IN (0, 1))
);

CREATE INDEX idx_user_address_user_default
    ON user_address (user_id, is_default, updated_at);
CREATE INDEX idx_cart_item_user_updated ON cart_item (user_id, updated_at);
