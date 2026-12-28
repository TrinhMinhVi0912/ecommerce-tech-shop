-- Task 41: Append-only loyalty points ledger with idempotency keys and versioned policy.
-- Repeatable migration safe for local and staging environments.

CREATE TABLE IF NOT EXISTS loyalty_ledger (
    entry_id INT NOT NULL AUTO_INCREMENT,
    user_id CHAR(36) NOT NULL,
    event_key VARCHAR(150) NOT NULL,
    entry_type VARCHAR(30) NOT NULL,
    points_delta INT NOT NULL,
    balance_after INT NOT NULL,
    policy_version VARCHAR(20) NOT NULL,
    reference_type VARCHAR(50) NULL,
    reference_id VARCHAR(100) NULL,
    description VARCHAR(500) NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (entry_id),
    CONSTRAINT fk_loyalty_ledger_user
        FOREIGN KEY (user_id) REFERENCES users(user_id),
    UNIQUE KEY uk_loyalty_ledger_event_key (event_key),
    INDEX idx_loyalty_ledger_user_time (user_id, created_at)
);
