-- Task 32: Shipping fee snapshots, tracking shipments, and webhook event audit/idempotency.
-- Repeatable migration safe for local and staging environments.

CREATE TABLE IF NOT EXISTS shipments (
    shipment_id INT NOT NULL AUTO_INCREMENT,
    order_id CHAR(36) NOT NULL,
    carrier_code VARCHAR(30) NOT NULL,
    tracking_code VARCHAR(100) NULL,
    shipping_fee DECIMAL(12, 0) NOT NULL DEFAULT 0,
    region_code VARCHAR(30) NOT NULL,
    receiver_name VARCHAR(255) NOT NULL,
    receiver_phone VARCHAR(30) NOT NULL,
    receiver_address VARCHAR(255) NOT NULL,
    receiver_district VARCHAR(100) NOT NULL,
    receiver_city VARCHAR(100) NOT NULL,
    status VARCHAR(30) NOT NULL,
    shipped_at DATETIME NULL,
    delivered_at DATETIME NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (shipment_id),
    CONSTRAINT fk_shipments_order
        FOREIGN KEY (order_id) REFERENCES orders(order_id)
        ON DELETE CASCADE,
    UNIQUE KEY uk_shipments_order_id (order_id),
    UNIQUE KEY uk_shipments_tracking_code (tracking_code),
    INDEX idx_shipments_status (status)
);

CREATE TABLE IF NOT EXISTS shipment_events (
    event_id INT NOT NULL AUTO_INCREMENT,
    shipment_id INT NOT NULL,
    status VARCHAR(30) NOT NULL,
    description VARCHAR(500) NULL,
    location VARCHAR(255) NULL,
    source VARCHAR(30) NOT NULL,
    actor VARCHAR(100) NULL,
    external_event_id VARCHAR(100) NULL,
    occurred_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (event_id),
    CONSTRAINT fk_shipment_events_shipment
        FOREIGN KEY (shipment_id) REFERENCES shipments(shipment_id)
        ON DELETE CASCADE,
    UNIQUE KEY uk_shipment_events_external_id (external_event_id),
    INDEX idx_shipment_events_shipment_time (shipment_id, occurred_at)
);
