-- Project 3 service-owned schema. Legacy columns and in-service foreign keys preserved.
USE notification_reporting_db;

CREATE TABLE IF NOT EXISTS `notifications` (
    `notification_id` INT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(150) NOT NULL,
    `message` VARCHAR(2000) NOT NULL,
    `type` ENUM('ASSESSMENT_SCORE', 'ENROLLMENT', 'ANNOUNCEMENT', 'COURSE_UPDATE', 'REMINDER') CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    `audience_type` ENUM('USER', 'CLASS', 'ROLE', 'ALL') CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    `target_user_id` INT NULL,
    `target_class_id` INT NULL,
    `target_role` ENUM('STUDENT', 'TEACHER', 'ADMIN') CHARACTER SET ascii COLLATE ascii_bin NULL,
    `created_by` INT NULL COMMENT 'NULL for system notifications (grades, enrollment)',
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    source_event_id VARCHAR(100) NULL,
    PRIMARY KEY (`notification_id`),
    KEY `idx_notifications_creator` (`created_by`),
    UNIQUE KEY unique_notification_source_event (source_event_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `notification_recipients` (
    `recipient_id` INT NOT NULL AUTO_INCREMENT,
    `notification_id` INT NOT NULL,
    `user_id` INT NOT NULL,
    `read_at` DATETIME(6) NULL,
    PRIMARY KEY (`recipient_id`),
    UNIQUE KEY `uq_notification_recipient` (`notification_id`, `user_id`),
    KEY `idx_notification_recipients_user` (`user_id`),
    CONSTRAINT `fk_notification_recipients_notification` FOREIGN KEY (`notification_id`)
        REFERENCES `notifications` (`notification_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS report_snapshots (
    report_snapshot_id CHAR(36) NOT NULL,
    metric_name VARCHAR(100) NOT NULL,
    metric_value JSON NOT NULL,
    captured_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (report_snapshot_id),
    KEY index_metric_captured (metric_name, captured_at)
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

CREATE TABLE IF NOT EXISTS processed_events (
    event_id VARCHAR(100) NOT NULL,
    consumer_name VARCHAR(100) NOT NULL,
    processed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (event_id, consumer_name)
) ENGINE=InnoDB;
