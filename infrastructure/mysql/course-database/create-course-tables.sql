-- Project 3 service-owned schema. Legacy columns and in-service foreign keys preserved.
USE course_db;

CREATE TABLE IF NOT EXISTS `classes` (
    `class_id` INT NOT NULL AUTO_INCREMENT,
    `class` VARCHAR(255) NOT NULL,
    `class_category` VARCHAR(255) NOT NULL,
    `teacher_id` INT NOT NULL,
    `description` TEXT NULL,
    `lesson_count` INT NOT NULL DEFAULT 0,
    `duration_hours` INT NOT NULL DEFAULT 0,
    `start_date` DATE NOT NULL,
    `end_date` DATE NOT NULL,
    `created_at` DATE NOT NULL DEFAULT (CURRENT_DATE),
    `created_by` INT NOT NULL,
    `updated_at` DATE NULL,
    `modified_by` INT NULL,
    course_status ENUM('DRAFT', 'PUBLISHED', 'ARCHIVED') NOT NULL DEFAULT 'DRAFT',
    level VARCHAR(50) NULL,
    published_at DATETIME(6) NULL,
    PRIMARY KEY (`class_id`),
    KEY `idx_classes_teacher` (`teacher_id`),
    KEY `idx_classes_creator` (`created_by`),
    KEY `idx_classes_modifier` (`modified_by`),
    KEY index_course_status_category (course_status, class_category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
