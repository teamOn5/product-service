CREATE TABLE order_inventory_reservation (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_uuid CHAR(36) NOT NULL UNIQUE,
    state VARCHAR(30) NOT NULL,
    expires_at TIMESTAMP(3) NULL,
    reservation_items JSON NOT NULL,
    INDEX idx_order_inventory_expiry (state, expires_at)
);
