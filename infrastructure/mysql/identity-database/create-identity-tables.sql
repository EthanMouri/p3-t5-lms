-- Project 3 service-owned schema. Legacy columns and in-service foreign keys preserved.
USE identity_db;

CREATE TABLE IF NOT EXISTS `users` (
    `user_id` INT NOT NULL AUTO_INCREMENT,
    `email` VARCHAR(255) NOT NULL,
    `first_name` VARCHAR(255) NOT NULL,
    `lastname` VARCHAR(255) NOT NULL,
    `roles` ENUM('STUDENT', 'TEACHER', 'ADMIN') CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    `password` VARCHAR(255) NOT NULL COMMENT 'Store a password hash, never plaintext',
    `created_at` DATE NOT NULL DEFAULT (CURRENT_DATE),
    `created_by` INT NULL,
    `updated_at` DATE NULL,
    `modified_by` INT NULL,
    account_status ENUM('ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    failed_login_attempts INT UNSIGNED NOT NULL DEFAULT 0,
    locked_until DATETIME(6) NULL,
    version BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (`user_id`),
    KEY `idx_users_creator` (`created_by`),
    KEY `idx_users_modifier` (`modified_by`),
    CONSTRAINT `chk_users_roles` CHECK (`roles` IN ('STUDENT', 'TEACHER', 'ADMIN')),
    CONSTRAINT `fk_users_creator` FOREIGN KEY (`created_by`)
        REFERENCES `users` (`user_id`) ON DELETE SET NULL ON UPDATE RESTRICT,
    CONSTRAINT `fk_users_modifier` FOREIGN KEY (`modified_by`)
        REFERENCES `users` (`user_id`) ON DELETE SET NULL ON UPDATE RESTRICT,
    UNIQUE KEY unique_user_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS refresh_tokens (
    refresh_token_id CHAR(36) NOT NULL,
    user_id INT NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expires_at DATETIME(6) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (refresh_token_id),
    UNIQUE KEY unique_refresh_token_hash (token_hash),
    CONSTRAINT foreign_key_refresh_token_user FOREIGN KEY (user_id)
        REFERENCES users(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS identity_audit_events (
    audit_event_id BIGINT NOT NULL AUTO_INCREMENT,
    user_id INT NULL,
    actor_user_id INT NULL,
    event_type VARCHAR(100) NOT NULL,
    occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    details JSON NULL,
    PRIMARY KEY (audit_event_id),
    CONSTRAINT foreign_key_audit_user FOREIGN KEY (user_id)
        REFERENCES users(user_id) ON DELETE SET NULL,
    CONSTRAINT foreign_key_audit_actor FOREIGN KEY (actor_user_id)
        REFERENCES users(user_id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS outbox_events (
    event_id CHAR(36) NOT NULL,
    aggregate_type VARCHAR(100) NOT NULL,
    aggregate_id VARCHAR(100) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload JSON NOT NULL,
    status ENUM('NEW','SENT') NOT NULL DEFAULT 'NEW',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    sent_at DATETIME(6) NULL,
    PRIMARY KEY (event_id),
    KEY index_outbox_status_created (status, created_at)
) ENGINE=InnoDB;
