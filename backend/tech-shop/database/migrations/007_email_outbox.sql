-- Task 36: Transactional email outbox with idempotency keys and retry tracking.
-- Repeatable migration safe for local and staging environments.

CREATE TABLE IF NOT EXISTS email_outbox (
    email_id INT NOT NULL AUTO_INCREMENT,
    event_key VARCHAR(150) NOT NULL,
    recipient VARCHAR(255) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    body TEXT NOT NULL,
    template_type VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL,
    retry_count INT NOT NULL DEFAULT 0,
    max_retries INT NOT NULL DEFAULT 3,
    last_error VARCHAR(500) NULL,
    next_retry_at DATETIME NULL,
    sent_at DATETIME NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (email_id),
    UNIQUE KEY uk_email_outbox_event_key (event_key),
    INDEX idx_email_outbox_status_retry (status, next_retry_at)
);
