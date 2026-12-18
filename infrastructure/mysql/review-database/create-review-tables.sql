-- Project 3 service-owned schema. Legacy columns and in-service foreign keys preserved.
USE review_db;

CREATE TABLE IF NOT EXISTS `reviews_from_students` (
    `user_id` INT NOT NULL,
    `class_id` INT NOT NULL,
    `rating` INT NOT NULL,
    `teacher_score` INT NOT NULL,
    `content_score` INT NOT NULL,
    `pacing_score` INT NOT NULL,
    `review_text` VARCHAR(255) NULL,
    `Likes` INT NOT NULL DEFAULT (0),
    `Dislikes` INT NOT NULL DEFAULT (0),
    `created_at` DATE NOT NULL DEFAULT (CURRENT_DATE),
    `modified_at` DATE NULL,
    moderation_status ENUM('VISIBLE', 'HIDDEN') NOT NULL DEFAULT 'VISIBLE',
    PRIMARY KEY (`user_id`, `class_id`),
    KEY `idx_reviews_from_students_class` (`class_id`),
    CONSTRAINT `chk_reviews_from_students_rating` CHECK (`rating` BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS review_eligibility (
    class_id INT NOT NULL,
    user_id INT NOT NULL,
    completed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (class_id, user_id)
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
