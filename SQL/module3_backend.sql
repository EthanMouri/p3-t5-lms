-- Run after SQL/LMS_DB.sql and SQL/module4_backend.sql, which you already ran.
-- Adds Module 3 tables only. Does not change assessment tables or existing data.
USE p2_lms;

CREATE TABLE IF NOT EXISTS course_modules (
    module_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    class_id INT NOT NULL,
    name VARCHAR(255) NOT NULL,
    position INT NOT NULL,
    created_by INT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (module_id),
    UNIQUE KEY uq_module_course (module_id, class_id),
    KEY idx_modules_course_order (class_id, position),
    CONSTRAINT chk_module_position CHECK (position >= 0),
    CONSTRAINT fk_module_class FOREIGN KEY (class_id) REFERENCES classes (class_id),
    CONSTRAINT fk_module_creator FOREIGN KEY (created_by) REFERENCES users (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- A module holds ordered references; full lesson bodies stay in MongoDB.
-- Existing assessment features use assessments.assessment_id as their SQL identity.
CREATE TABLE IF NOT EXISTS module_items (
    item_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    class_id INT NOT NULL,
    module_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    kind VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    lesson_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
    assessment_id INT NULL,
    position INT NOT NULL,
    PRIMARY KEY (item_id),
    UNIQUE KEY uq_module_item_lesson (lesson_id),
    UNIQUE KEY uq_module_item_assessment (assessment_id),
    KEY idx_module_items_order (module_id, position),
    CONSTRAINT chk_module_item_position CHECK (position >= 0),
    CONSTRAINT chk_module_item_kind CHECK (
        (kind = 'LESSON' AND lesson_id IS NOT NULL AND assessment_id IS NULL)
        OR (kind = 'ASSESSMENT' AND lesson_id IS NULL AND assessment_id IS NOT NULL)
    ),
    CONSTRAINT fk_module_item_module FOREIGN KEY (module_id, class_id)
        REFERENCES course_modules (module_id, class_id),
    CONSTRAINT fk_module_item_assessment FOREIGN KEY (assessment_id)
        REFERENCES assessments (assessment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- MySQL cannot create a foreign key to MongoDB. The upcoming lesson API must
-- verify that each referenced lesson exists and belongs to the same course.
-- The assessment API must also verify the referenced assessment's course.
