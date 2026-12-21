CREATE TABLE IF NOT EXISTS enrollment_course_lifecycle (
    class_id INT PRIMARY KEY,
    archived BOOLEAN NOT NULL DEFAULT FALSE
) ENGINE=InnoDB;
ALTER TABLE student_classes ADD COLUMN progress_revision BIGINT NULL;
CREATE TABLE IF NOT EXISTS assessment_module_guard (
    class_id INT NOT NULL,
    module_id VARCHAR(100) NOT NULL,
    deleting BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY(class_id,module_id)
) ENGINE=InnoDB;
ALTER TABLE assessments ADD COLUMN reference_version BIGINT NOT NULL DEFAULT 0, ADD COLUMN reference_position INT NULL;
