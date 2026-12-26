-- Task 35: Password recovery tokens (SHA-256 hash stored, single-use, 15m TTL) and JWT session revocation.
-- Repeatable migration safe for local and staging environments.

SET @column_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
      AND COLUMN_NAME = 'password_changed_at'
);
SET @migration_sql = IF(
    @column_exists = 0,
    'ALTER TABLE users ADD COLUMN password_changed_at DATETIME NULL',
    'SELECT ''users.password_changed_at already exists'''
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    token_id INT NOT NULL AUTO_INCREMENT,
    user_id CHAR(36) NOT NULL,
    token_hash CHAR(64) NOT NULL,
    expires_at DATETIME NOT NULL,
    used_at DATETIME NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (token_id),
    CONSTRAINT fk_password_reset_tokens_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE,
    UNIQUE KEY uk_password_reset_token_hash (token_hash),
    INDEX idx_password_reset_tokens_user_created (user_id, created_at)
);
