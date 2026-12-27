CREATE TABLE orders (
    id              BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id     BIGINT        NOT NULL,
    restaurant_id   BIGINT        NOT NULL,
    rider_id        BIGINT        NULL,
    status          VARCHAR(20)   NOT NULL,
    paid            BOOLEAN       NOT NULL DEFAULT FALSE,
    total           DECIMAL(10,2) NOT NULL,
    drop_lat        DOUBLE        NOT NULL,
    drop_lng        DOUBLE        NOT NULL,
    idempotency_key VARCHAR(100)  NOT NULL,
    request_hash    CHAR(64)      NOT NULL,
    created_at      TIMESTAMP(6)  NOT NULL,
    updated_at      TIMESTAMP(6)  NOT NULL,
    CONSTRAINT uq_orders_idempotency UNIQUE (customer_id, idempotency_key),
    CONSTRAINT fk_orders_customer FOREIGN KEY (customer_id) REFERENCES users (id),
    CONSTRAINT fk_orders_restaurant FOREIGN KEY (restaurant_id) REFERENCES restaurants (user_id),
    CONSTRAINT fk_orders_rider FOREIGN KEY (rider_id) REFERENCES riders (user_id),
    INDEX idx_orders_status (status)
);

CREATE TABLE order_items (
    order_id BIGINT        NOT NULL,
    name     VARCHAR(100)  NOT NULL,
    quantity INT           NOT NULL,
    price    DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_items_order FOREIGN KEY (order_id) REFERENCES orders (id)
);
