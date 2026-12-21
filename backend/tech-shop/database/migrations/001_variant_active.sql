-- Safe for repeatable local setup. Existing variants remain available.
SET @column_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'product_variants'
      AND COLUMN_NAME = 'is_active'
);
SET @migration_sql = IF(
    @column_exists = 0,
    'ALTER TABLE product_variants ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE',
    'SELECT ''product_variants.is_active already exists'''
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;
