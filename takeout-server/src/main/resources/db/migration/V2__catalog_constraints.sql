ALTER TABLE dish
    ADD CONSTRAINT uk_dish_name UNIQUE (name);

CREATE INDEX idx_dish_category_enabled ON dish (category_id, enabled);
