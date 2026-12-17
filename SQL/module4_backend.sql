-- Apply once after LMS_DB.sql to a database that has not received this migration.
ALTER TABLE classes
    ADD COLUMN description TEXT NULL,
    ADD COLUMN lesson_count INT NOT NULL DEFAULT 0,
    ADD COLUMN duration_hours INT NOT NULL DEFAULT 0;

ALTER TABLE assessments
    ADD COLUMN description VARCHAR(1000) NOT NULL DEFAULT '',
    ADD COLUMN module_id VARCHAR(100) NOT NULL DEFAULT '';

CREATE TABLE assessment_questions (
    assessment_id INT NOT NULL,
    question_id VARCHAR(100) NOT NULL,
    prompt VARCHAR(1000) NOT NULL,
    position INT NOT NULL,
    PRIMARY KEY (assessment_id, question_id),
    FOREIGN KEY (assessment_id) REFERENCES assessments (assessment_id)
) ENGINE=InnoDB;

CREATE TABLE assessment_options (
    assessment_id INT NOT NULL,
    question_id VARCHAR(100) NOT NULL,
    option_id VARCHAR(100) NOT NULL,
    label VARCHAR(500) NOT NULL,
    position INT NOT NULL,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (assessment_id, question_id, option_id),
    FOREIGN KEY (assessment_id, question_id)
        REFERENCES assessment_questions (assessment_id, question_id)
) ENGINE=InnoDB;
