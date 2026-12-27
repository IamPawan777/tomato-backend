CREATE TABLE offers (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id   BIGINT       NOT NULL,
    rider_id   BIGINT       NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_offers_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_offers_rider FOREIGN KEY (rider_id) REFERENCES riders (user_id),
    INDEX idx_offers_order (order_id),
    INDEX idx_offers_rider (rider_id, status)
);
