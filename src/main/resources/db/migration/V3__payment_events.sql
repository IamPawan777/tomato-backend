CREATE TABLE payment_events (
    event_id    VARCHAR(100) NOT NULL PRIMARY KEY,
    order_id    BIGINT       NOT NULL,
    received_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_events_order FOREIGN KEY (order_id) REFERENCES orders (id)
);
