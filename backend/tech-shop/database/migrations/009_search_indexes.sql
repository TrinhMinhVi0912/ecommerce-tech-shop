-- Task 39: Indexes supporting product search suggestions and facets on MySQL.
-- Repeatable migration safe for local and staging environments.

SET @idx_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'products'
      AND INDEX_NAME = 'idx_products_active_name'
);
SET @sql = IF(
    @idx_exists = 0,
    'CREATE INDEX idx_products_active_name ON products (is_active, name)',
    'SELECT ''idx_products_active_name already exists'''
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'brands'
      AND INDEX_NAME = 'idx_brands_name'
);
SET @sql = IF(
    @idx_exists = 0,
    'CREATE INDEX idx_brands_name ON brands (name)',
    'SELECT ''idx_brands_name already exists'''
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'categories'
      AND INDEX_NAME = 'idx_categories_name'
);
SET @sql = IF(
    @idx_exists = 0,
    'CREATE INDEX idx_categories_name ON categories (name)',
    'SELECT ''idx_categories_name already exists'''
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
