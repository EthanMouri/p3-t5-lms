-- Optional local demo. Set this to an existing teacher's user_id before running.
SET @teacher_id = NULL;

START TRANSACTION;
INSERT INTO classes (`class`, class_category, teacher_id, start_date, end_date,
                     created_by, description, lesson_count, duration_hours)
VALUES ('Spring Boot REST APIs', 'Development', @teacher_id, CURRENT_DATE,
        DATE_ADD(CURRENT_DATE, INTERVAL 90 DAY), @teacher_id,
        'Build Spring Boot REST endpoints and practice HTTP methods and status codes.', 1, 1);
SET @course_id = LAST_INSERT_ID();

INSERT INTO assessments (class_id, name, description, module_id)
VALUES (@course_id, 'REST API Fundamentals', 'Check your understanding of HTTP methods and status codes.',
        'rest-fundamentals');
SET @assessment_id = LAST_INSERT_ID();

INSERT INTO assessment_questions (assessment_id, question_id, prompt, position)
VALUES (@assessment_id, 'read', 'Which HTTP method retrieves an existing resource?', 1),
       (@assessment_id, 'created', 'Which response status indicates that a resource was created?', 2),
       (@assessment_id, 'missing', 'Which response status indicates that a resource could not be found?', 3);

INSERT INTO assessment_options (assessment_id, question_id, option_id, label, position, is_correct)
VALUES (@assessment_id, 'read', 'post', 'POST', 1, FALSE),
       (@assessment_id, 'read', 'get', 'GET', 2, TRUE),
       (@assessment_id, 'read', 'delete', 'DELETE', 3, FALSE),
       (@assessment_id, 'created', '200', '200 OK', 1, FALSE),
       (@assessment_id, 'created', '204', '204 No Content', 2, FALSE),
       (@assessment_id, 'created', '201', '201 Created', 3, TRUE),
       (@assessment_id, 'missing', '404', '404 Not Found', 1, TRUE),
       (@assessment_id, 'missing', '400', '400 Bad Request', 2, FALSE),
       (@assessment_id, 'missing', '500', '500 Internal Server Error', 3, FALSE);
COMMIT;
