-- Task 31: Normalized product specifications for filtering and comparison.
-- Repeatable migration safe for local and staging environments.

CREATE TABLE IF NOT EXISTS product_specs (
    spec_id INT NOT NULL AUTO_INCREMENT,
    product_id INT NOT NULL,
    spec_key VARCHAR(50) NOT NULL,
    spec_value VARCHAR(255) NOT NULL,
    normalized_value VARCHAR(255) NOT NULL,
    numeric_value DECIMAL(12, 2) NULL,
    unit VARCHAR(30) NULL,
    PRIMARY KEY (spec_id),
    CONSTRAINT fk_product_specs_product
        FOREIGN KEY (product_id) REFERENCES products(product_id)
        ON DELETE CASCADE,
    UNIQUE KEY uk_product_spec_key_value (product_id, spec_key, normalized_value),
    INDEX idx_product_specs_key_norm (spec_key, normalized_value, product_id),
    INDEX idx_product_specs_key_num (spec_key, numeric_value, product_id)
);

-- Best-effort backfill of common specs from existing active variant attributes.
-- Existing variant_attributes remain untouched for SKU compatibility.
INSERT IGNORE INTO product_specs (product_id, spec_key, spec_value, normalized_value, numeric_value, unit)
SELECT DISTINCT
    pv.product_id,
    CASE
        WHEN LOWER(TRIM(a.name)) IN ('cpu', 'vi xử lý', 'vi xu ly', 'processor') THEN 'CPU'
        WHEN LOWER(TRIM(a.name)) IN ('ram', 'bộ nhớ', 'bo nho', 'memory') THEN 'RAM'
        WHEN LOWER(TRIM(a.name)) IN ('gpu', 'card đồ họa', 'card do hoa', 'vga', 'graphics') THEN 'GPU'
        WHEN LOWER(TRIM(a.name)) IN ('screen', 'màn hình', 'man hinh', 'display', 'kích thước màn hình') THEN 'SCREEN'
        WHEN LOWER(TRIM(a.name)) IN ('storage', 'ổ cứng', 'o cung', 'ssd', 'hdd', 'rom') THEN 'STORAGE'
        ELSE UPPER(REPLACE(TRIM(a.name), ' ', '_'))
    END AS spec_key,
    TRIM(av.value) AS spec_value,
    UPPER(REGEXP_REPLACE(TRIM(av.value), '[[:space:]]+', ' ')) AS normalized_value,
    NULL AS numeric_value,
    NULL AS unit
FROM product_variants pv
JOIN variant_attributes va ON va.variant_id = pv.variant_id
JOIN attribute_values av ON av.attr_value_id = va.attr_value_id
JOIN attributes a ON a.attribute_id = av.attribute_id
WHERE pv.is_active = TRUE
  AND TRIM(av.value) <> ''
  AND LOWER(TRIM(a.name)) IN (
      'cpu', 'vi xử lý', 'vi xu ly', 'processor',
      'ram', 'bộ nhớ', 'bo nho', 'memory',
      'gpu', 'card đồ họa', 'card do hoa', 'vga', 'graphics',
      'screen', 'màn hình', 'man hinh', 'display', 'kích thước màn hình',
      'storage', 'ổ cứng', 'o cung', 'ssd', 'hdd', 'rom'
  );
