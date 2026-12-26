-- Task 37: Flash sale campaigns and SKU items with [start, end) window and quota tracking.
-- Repeatable migration safe for local and staging environments.

CREATE TABLE IF NOT EXISTS flash_sale_campaigns (
    campaign_id INT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    start_time DATETIME NOT NULL,
    end_time DATETIME NOT NULL,
    allow_coupon_stacking BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (campaign_id),
    INDEX idx_flash_sale_window (is_active, start_time, end_time)
);

CREATE TABLE IF NOT EXISTS flash_sale_items (
    item_id INT NOT NULL AUTO_INCREMENT,
    campaign_id INT NOT NULL,
    variant_id INT NOT NULL,
    sale_price DECIMAL(12, 0) NOT NULL,
    quota INT NOT NULL,
    sold_count INT NOT NULL DEFAULT 0,
    PRIMARY KEY (item_id),
    CONSTRAINT fk_flash_sale_items_campaign
        FOREIGN KEY (campaign_id) REFERENCES flash_sale_campaigns(campaign_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_flash_sale_items_variant
        FOREIGN KEY (variant_id) REFERENCES product_variants(variant_id),
    UNIQUE KEY uk_flash_sale_campaign_variant (campaign_id, variant_id),
    INDEX idx_flash_sale_items_variant (variant_id)
);
