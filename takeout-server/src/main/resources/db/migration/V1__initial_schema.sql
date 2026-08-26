CREATE TABLE admin_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(32) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(32) NOT NULL,
    role VARCHAR(32) NOT NULL DEFAULT 'STAFF',
    enabled TINYINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_admin_user PRIMARY KEY (id),
    CONSTRAINT uk_admin_user_username UNIQUE (username),
    CONSTRAINT ck_admin_user_enabled CHECK (enabled IN (0, 1))
);

CREATE TABLE category (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(64) NOT NULL,
    type VARCHAR(16) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    enabled TINYINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_category PRIMARY KEY (id),
    CONSTRAINT uk_category_name_type UNIQUE (name, type),
    CONSTRAINT ck_category_enabled CHECK (enabled IN (0, 1))
);

CREATE TABLE dish (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category_id BIGINT NOT NULL,
    name VARCHAR(64) NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    image_url VARCHAR(512),
    description VARCHAR(512),
    enabled TINYINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_dish PRIMARY KEY (id),
    CONSTRAINT fk_dish_category FOREIGN KEY (category_id) REFERENCES category (id),
    CONSTRAINT ck_dish_enabled CHECK (enabled IN (0, 1)),
    CONSTRAINT ck_dish_price CHECK (price >= 0)
);

CREATE INDEX idx_admin_user_enabled ON admin_user (enabled);
CREATE INDEX idx_category_type_enabled_sort ON category (type, enabled, sort_order);
CREATE INDEX idx_dish_category_id ON dish (category_id);
