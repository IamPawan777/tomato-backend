ALTER TABLE orders ADD COLUMN status_changed_at TIMESTAMP(6) NULL;
UPDATE orders SET status_changed_at = updated_at;
ALTER TABLE orders MODIFY status_changed_at TIMESTAMP(6) NOT NULL;
