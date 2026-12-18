-- Project 3 service-owned schema. Legacy columns and in-service foreign keys preserved.
USE enrollment_assessment_db;

CREATE TABLE IF NOT EXISTS `student_classes` (
    `class_id` INT NOT NULL,
    `student_id` INT NOT NULL,
    `feedback_from_teacher` TEXT NULL,
    enrollment_status ENUM('PENDING', 'CONFIRMED', 'REJECTED', 'COMPLETED') NOT NULL DEFAULT 'PENDING',
    requested_at DATETIME(6) NULL,
    decided_at DATETIME(6) NULL,
    rejection_reason VARCHAR(255) NULL,
    completed_at DATETIME(6) NULL,
    PRIMARY KEY (`class_id`, `student_id`),
    KEY `idx_student_classes_student` (`student_id`),
    KEY index_enrollment_status (enrollment_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `assessments` (
    `assessment_id` INT NOT NULL AUTO_INCREMENT,
    `class_id` INT NOT NULL,
    `name` VARCHAR(255) NOT NULL,
    `description` VARCHAR(1000) NOT NULL DEFAULT '',
    `module_id` VARCHAR(100) NOT NULL DEFAULT '',
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    `created_by` INT NOT NULL,
    `modified_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    `modified_by` INT NOT NULL,
    `deleted_at` DATETIME(6) NULL,
    PRIMARY KEY (`assessment_id`),
    KEY `idx_assessments_class` (`class_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `grades` (
    `assessment_id` INT NOT NULL,
    `student_id` INT NOT NULL,
    `point_grade` INT NOT NULL,
    `point_total` INT NOT NULL,
    `feedback` TEXT NOT NULL,
    `submitted_at` DATETIME(6) NOT NULL,
    `attempt_id` VARCHAR(36) NOT NULL,
    PRIMARY KEY (`assessment_id`, `student_id`),
    KEY `idx_grades_student` (`student_id`),
    CONSTRAINT `fk_grades_assessment` FOREIGN KEY (`assessment_id`)
        REFERENCES `assessments` (`assessment_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `assessment_questions` (
    assessment_id INT NOT NULL,
    question_id VARCHAR(100) NOT NULL,
    prompt VARCHAR(1000) NOT NULL,
    position INT NOT NULL,
    PRIMARY KEY (assessment_id, question_id),
    FOREIGN KEY (assessment_id) REFERENCES assessments (assessment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `assessment_options` (
    assessment_id INT NOT NULL,
    question_id VARCHAR(100) NOT NULL,
    option_id VARCHAR(100) NOT NULL,
    label VARCHAR(500) NOT NULL,
    position INT NOT NULL,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (assessment_id, question_id, option_id),
    FOREIGN KEY (assessment_id, question_id)
        REFERENCES assessment_questions (assessment_id, question_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `assessment_grade_events` (
    attempt_id VARCHAR(36) PRIMARY KEY,
    assessment_id INT NOT NULL,
    student_id INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    created_by INT NOT NULL,
    FOREIGN KEY(assessment_id) REFERENCES assessments(assessment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `assessment_content` (
    `_id` VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    `assessment_id` INT NOT NULL,
    `class_id` INT NOT NULL,
    `module_id` VARCHAR(100) NOT NULL,
    `created_at` DATETIME(6) NOT NULL,
    `created_by` INT NOT NULL,
    `deleted_at` DATETIME(6) NULL,
    `version` INT NOT NULL DEFAULT 1,
    `modified_at` DATETIME(6) NULL,
    `modified_by` INT NULL,
    `draft` JSON NOT NULL,
    `published` JSON NULL,
    `draft_summary` JSON NOT NULL,
    `published_summary` JSON NULL,
    `published_version` INT NULL,
    `publication_status` ENUM('Draft', 'Published', 'Draft changes') NOT NULL,
    PRIMARY KEY (`_id`),
    UNIQUE KEY unique_assessment_content_assessment (assessment_id),
    KEY index_assessment_content_course_module (class_id, module_id),
    CONSTRAINT foreign_key_assessment_content_assessment FOREIGN KEY (assessment_id) REFERENCES assessments(assessment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `assessment_attempts` (
    `_id` VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    `request_id` VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    `assessment_id` INT NOT NULL,
    `class_id` INT NOT NULL,
    `module_id` VARCHAR(100) NOT NULL,
    `student_id` INT NOT NULL,
    `title` TEXT NOT NULL,
    `description` TEXT NOT NULL,
    `status` ENUM('IN_PROGRESS', 'SUBMITTED') NOT NULL,
    `started_at` DATETIME(6) NOT NULL,
    `deadline_at` DATETIME(6) NOT NULL,
    `submitted_at` DATETIME(6) NULL,
    `snapshot` JSON NOT NULL,
    `answers` JSON NOT NULL,
    `answer_revision` INT NOT NULL DEFAULT 0,
    `earned_points` INT NULL,
    `total_points` INT NOT NULL,
    `feedback` TEXT NOT NULL,
    `grade_synced` BOOLEAN NOT NULL DEFAULT FALSE,
    `expired` BOOLEAN NOT NULL DEFAULT FALSE,
    `graded_at` DATETIME(6) NULL,
    `created_at` DATETIME(6) NOT NULL,
    `created_by` INT NOT NULL,
    `modified_at` DATETIME(6) NULL,
    `modified_by` INT NULL,
    active_attempt_marker TINYINT GENERATED ALWAYS AS (CASE WHEN status = 'IN_PROGRESS' THEN 1 ELSE NULL END) STORED,
    PRIMARY KEY (`_id`),
    UNIQUE KEY unique_assessment_attempt_request (assessment_id, student_id, request_id),
    UNIQUE KEY unique_active_assessment_attempt (assessment_id, student_id, active_attempt_marker),
    KEY index_attempt_status_deadline (status, deadline_at),
    KEY index_attempt_course_student_start (class_id, student_id, started_at),
    KEY index_attempt_status_grade_sync (status, grade_synced),
    CONSTRAINT foreign_key_attempt_assessment FOREIGN KEY (assessment_id) REFERENCES assessments(assessment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS enrollment_saga_state (
    saga_id CHAR(36) NOT NULL,
    class_id INT NOT NULL,
    student_id INT NOT NULL,
    current_step VARCHAR(100) NOT NULL,
    saga_status ENUM('STARTED','COMPENSATING','COMPLETED','FAILED') NOT NULL DEFAULT 'STARTED',
    failure_reason VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (saga_id),
    UNIQUE KEY unique_enrollment_saga (class_id, student_id),
    CONSTRAINT foreign_key_saga_enrollment FOREIGN KEY (class_id, student_id)
        REFERENCES student_classes(class_id, student_id)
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
