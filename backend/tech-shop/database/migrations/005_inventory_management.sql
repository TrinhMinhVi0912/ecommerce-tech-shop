-- Task 34: Inventory movements (immutable audit log), per-SKU low-stock threshold, and deduplicated alerts.
-- Repeatable migration safe for local and staging environments.

SET @column_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'product_variants'
      AND COLUMN_NAME = 'low_stock_threshold'
);
SET @migration_sql = IF(
    @column_exists = 0,
    'ALTER TABLE product_variants ADD COLUMN low_stock_threshold INT NOT NULL DEFAULT 5',
    'SELECT ''product_variants.low_stock_threshold already exists'''
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

CREATE TABLE IF NOT EXISTS inventory_movements (
    movement_id INT NOT NULL AUTO_INCREMENT,
    variant_id INT NOT NULL,
    movement_type VARCHAR(30) NOT NULL,
    quantity_delta INT NOT NULL,
    stock_before INT NOT NULL,
    stock_after INT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    reference_type VARCHAR(50) NULL,
    reference_id VARCHAR(100) NULL,
    actor VARCHAR(100) NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (movement_id),
    CONSTRAINT fk_inventory_movements_variant
        FOREIGN KEY (variant_id) REFERENCES product_variants(variant_id),
    INDEX idx_inv_movements_variant_time (variant_id, created_at)
);

CREATE TABLE IF NOT EXISTS low_stock_alerts (
    alert_id INT NOT NULL AUTO_INCREMENT,
    variant_id INT NOT NULL,
    stock_at_trigger INT NOT NULL,
    threshold_at_trigger INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    triggered_at DATETIME NOT NULL,
    resolved_at DATETIME NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (alert_id),
    CONSTRAINT fk_low_stock_alerts_variant
        FOREIGN KEY (variant_id) REFERENCES product_variants(variant_id),
    INDEX idx_low_stock_alerts_variant_status (variant_id, status)
);
