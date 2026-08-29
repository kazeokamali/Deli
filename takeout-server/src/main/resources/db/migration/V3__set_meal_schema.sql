CREATE TABLE set_meal (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category_id BIGINT NOT NULL,
    name VARCHAR(64) NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    image_url VARCHAR(512),
    description VARCHAR(512),
    enabled TINYINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_set_meal PRIMARY KEY (id),
    CONSTRAINT uk_set_meal_name UNIQUE (name),
    CONSTRAINT fk_set_meal_category FOREIGN KEY (category_id) REFERENCES category (id),
    CONSTRAINT ck_set_meal_enabled CHECK (enabled IN (0, 1)),
    CONSTRAINT ck_set_meal_price CHECK (price >= 0)
);

CREATE TABLE set_meal_dish (
    id BIGINT NOT NULL AUTO_INCREMENT,
    set_meal_id BIGINT NOT NULL,
    dish_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    CONSTRAINT pk_set_meal_dish PRIMARY KEY (id),
    CONSTRAINT uk_set_meal_dish UNIQUE (set_meal_id, dish_id),
    CONSTRAINT fk_set_meal_dish_set_meal
        FOREIGN KEY (set_meal_id) REFERENCES set_meal (id) ON DELETE CASCADE,
    CONSTRAINT fk_set_meal_dish_dish FOREIGN KEY (dish_id) REFERENCES dish (id),
    CONSTRAINT ck_set_meal_dish_quantity CHECK (quantity > 0)
);

CREATE INDEX idx_set_meal_category_enabled ON set_meal (category_id, enabled);
CREATE INDEX idx_set_meal_dish_dish_id ON set_meal_dish (dish_id);
