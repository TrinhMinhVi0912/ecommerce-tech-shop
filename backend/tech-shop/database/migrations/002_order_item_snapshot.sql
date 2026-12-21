-- Nullable fields preserve compatibility with existing orders.
SET @column_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'order_items'
      AND COLUMN_NAME = 'product_name_snapshot'
);
SET @migration_sql = IF(@column_exists = 0,
    'ALTER TABLE order_items ADD COLUMN product_name_snapshot VARCHAR(255) NULL',
    'SELECT ''order_items.product_name_snapshot already exists''');
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

SET @column_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'order_items'
      AND COLUMN_NAME = 'sku_snapshot'
);
SET @migration_sql = IF(@column_exists = 0,
    'ALTER TABLE order_items ADD COLUMN sku_snapshot VARCHAR(255) NULL',
    'SELECT ''order_items.sku_snapshot already exists''');
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

SET @column_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'order_items'
      AND COLUMN_NAME = 'attributes_snapshot'
);
SET @migration_sql = IF(@column_exists = 0,
    'ALTER TABLE order_items ADD COLUMN attributes_snapshot TEXT NULL',
    'SELECT ''order_items.attributes_snapshot already exists''');
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;
