-- Adds one separate Java Foundations demo course, 10 modules, and 40 references.
-- Preserves the existing REST course and all existing assessment records.
-- Teacher and student must already exist; no passwords are inserted here.
USE p2_lms;
-- Match the existing LMS tables when creating text variables and this routine.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
SET @java_teacher_email = 'teacher@example.com';
SET @java_student_email = 'student@example.com';

-- This temporary helper validates relationships and rolls back on any error.
-- The script removes the helper after successful execution.
DROP PROCEDURE IF EXISTS lms_insert_java_demo_v1;
DELIMITER $$
CREATE PROCEDURE lms_insert_java_demo_v1()
BEGIN
    DECLARE v_teacher INT;
    DECLARE v_student INT;
    DECLARE v_course INT;
    DECLARE v_count INT;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        DROP TEMPORARY TABLE IF EXISTS java_demo_modules;
        DROP TEMPORARY TABLE IF EXISTS java_demo_lessons;
        RESIGNAL;
    END;

    SELECT COUNT(*), MAX(user_id) INTO v_count, v_teacher
    FROM users WHERE email = @java_teacher_email AND roles = 'TEACHER';
    IF v_count <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Create exactly one matching TEACHER account before inserting the Java demo.';
    END IF;
    SELECT COUNT(*), MAX(user_id) INTO v_count, v_student
    FROM users WHERE email = @java_student_email AND roles = 'STUDENT';
    IF v_count <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Create exactly one matching STUDENT account before inserting the Java demo.';
    END IF;

    CREATE TEMPORARY TABLE java_demo_modules (
        module_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
        name VARCHAR(255) NOT NULL,
        position INT NOT NULL
    );
    INSERT INTO java_demo_modules (module_id, name, position) VALUES
        ('dc20fddb-b01e-444a-9f83-5e98558463c5', 'Getting Started with Java', 0),
        ('ef448b85-6107-43f0-b779-6f429f089532', 'Expressions and Decisions', 1),
        ('599dd930-2fe2-4f4d-903d-3cb122e11076', 'Repeating Work with Loops', 2),
        ('02d0b7e8-0e06-4f69-abf3-ca7e006d4b43', 'Methods and Clear Program Structure', 3),
        ('94526c35-92fa-4054-84b6-b5885a602da8', 'Arrays and Working with Groups', 4),
        ('d7a117cd-fc62-433b-b71b-4a49a81fe8e1', 'Classes and Object Design', 5),
        ('a3ac4440-fb25-4e11-aaaa-e1dddb90afec', 'Inheritance and Interfaces', 6),
        ('5628e249-511f-4fcb-9e5f-2a8b0b0f4eb1', 'Collections and Stable Identity', 7),
        ('51be1190-5117-4f5e-a2aa-4390c76bc56b', 'Input, Exceptions, and Files', 8),
        ('0f900efc-cafb-4b29-bb9e-eb306ac837e2', 'Project: Build a Learning Tracker', 9);
    CREATE TEMPORARY TABLE java_demo_lessons (
        item_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
        module_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
        lesson_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
        position INT NOT NULL,
        lesson_name VARCHAR(255) NOT NULL
    );
    INSERT INTO java_demo_lessons (item_id, module_id, lesson_id, position, lesson_name) VALUES
        ('3a25763f-23bc-45b7-9d62-c9a349fa048c', 'dc20fddb-b01e-444a-9f83-5e98558463c5', 'd0ee025f-a0ab-484b-aa25-cbc28e6249c2', 0, 'Your First Java Program'),
        ('2c77a177-393f-4e6f-84c0-bf5208719f55', 'dc20fddb-b01e-444a-9f83-5e98558463c5', 'b4a71b11-4b9f-4231-a5e5-eda5e38e2ccc', 1, 'Variables and Updating Values'),
        ('dc9dc682-9c73-48d7-8895-da4ae0961348', 'dc20fddb-b01e-444a-9f83-5e98558463c5', 'cede4367-bb68-4374-a914-901b42c164a0', 2, 'Types, Strings, and Readable Output'),
        ('89e2f0c2-1f82-4cef-88be-552dc8b5ddf5', 'ef448b85-6107-43f0-b779-6f429f089532', '83d3e262-fd55-43f3-a1df-32118d4ec7ef', 0, 'Arithmetic and Percentage Calculations'),
        ('e751fd3c-b308-4fee-aaa6-024a483b0e59', 'ef448b85-6107-43f0-b779-6f429f089532', 'b4d268c7-6539-4dcc-adb4-414a1594d40f', 1, 'Comparisons and Boolean Logic'),
        ('5c598500-672d-42e7-b7a3-3290fb496646', 'ef448b85-6107-43f0-b779-6f429f089532', '8d29b319-057b-4618-b8d2-9d61531c2a5b', 2, 'Choosing Paths with if and else'),
        ('83bbbf4a-3be5-4e69-b888-52f611cda1f3', 'ef448b85-6107-43f0-b779-6f429f089532', '7d0794f6-88b3-48c2-a35b-be44b652f5a8', 3, 'Selecting Named Cases with switch'),
        ('84e8c334-8468-43ed-93d3-a32dcfb004dc', '599dd930-2fe2-4f4d-903d-3cb122e11076', '3022b3c2-8e29-4a0a-a11b-831e722675e6', 0, 'while Loops and Changing State'),
        ('f99d6742-e1b0-4e5e-bf1b-bc6042c11874', '599dd930-2fe2-4f4d-903d-3cb122e11076', '8d8e82bb-0764-445e-9dcf-fa33443832dd', 1, 'do-while and Running at Least Once'),
        ('07281aa8-8c72-4193-bc89-367e0dbe146c', '599dd930-2fe2-4f4d-903d-3cb122e11076', 'ab1a0e7b-f956-45ab-bf98-6780441e83d7', 2, 'for Loops and Predictable Counts'),
        ('797113ee-c34b-4a99-8aef-81916568bc51', '599dd930-2fe2-4f4d-903d-3cb122e11076', '38390a47-ddec-43cd-b510-ff4eb12ce9a2', 3, 'break, continue, and Loop Boundaries'),
        ('f035e8d8-0b7e-44e6-b014-560d3f0d2710', '599dd930-2fe2-4f4d-903d-3cb122e11076', 'ada06603-6c50-403a-946d-48ff1425d443', 4, 'Nested Loops and Tracing Repetitions'),
        ('f057b6df-19f9-4cd0-a880-e843f6896ebd', '02d0b7e8-0e06-4f69-abf3-ca7e006d4b43', 'd2fe092e-a541-4223-bf6e-76395567031a', 0, 'Methods and Parameters'),
        ('a8bfe010-2de4-476c-8e05-fe1a78e65429', '02d0b7e8-0e06-4f69-abf3-ca7e006d4b43', '039a3834-1264-4634-9008-d3f42d3691f3', 1, 'Returning Results and Validating Inputs'),
        ('c8ee00e2-3f74-4be1-bfb1-874580763eb5', '02d0b7e8-0e06-4f69-abf3-ca7e006d4b43', '439db020-73f6-4e74-9dcd-da9c5d0b2ab9', 2, 'Scope, Constants, and Refactoring'),
        ('a48f4da0-48de-4793-bf4b-ff1b339eb78d', '94526c35-92fa-4054-84b6-b5885a602da8', '139aa60d-cf2a-4456-bc6a-3b00ed6769e1', 0, 'Creating Arrays and Using Indexes'),
        ('50e3731f-3128-4b00-83a4-c4e1b369cd19', '94526c35-92fa-4054-84b6-b5885a602da8', 'a64eb5bc-001f-4c95-828f-f3587bd2d24f', 1, 'Traversing Arrays and Counting Completion'),
        ('313c6dbe-000b-4108-b463-460edfb9eae0', '94526c35-92fa-4054-84b6-b5885a602da8', 'cc5a49fa-af0d-4ebf-b89c-47aabd1ab3d8', 2, 'Searching and Sorting Arrays'),
        ('8850d579-0375-4cbb-b837-e6874b7df94c', '94526c35-92fa-4054-84b6-b5885a602da8', 'c165849d-2153-4f60-ba8f-b02274bcbb70', 3, 'Nested Arrays and Variable Module Sizes'),
        ('3156516f-85f1-4103-b9d5-849c76c55a1d', 'd7a117cd-fc62-433b-b71b-4a49a81fe8e1', 'c5fa2cc4-3b89-4b1a-b9b9-3064fadd4dcf', 0, 'Classes, Objects, and Instance State'),
        ('00226b04-2a09-4c3f-9146-06c1cb9d97ea', 'd7a117cd-fc62-433b-b71b-4a49a81fe8e1', '23baf9a1-0665-49d9-b6eb-1a8ee2e34b13', 1, 'Constructors and Required Values'),
        ('22abb057-049e-48c2-806d-727ea3cc1bb8', 'd7a117cd-fc62-433b-b71b-4a49a81fe8e1', '5ee6aab7-6a14-4dd3-b6b6-46c75bcf28fd', 2, 'Encapsulation and Safe State Changes'),
        ('0284442a-e6fb-4b30-9c02-1c7a09a9d999', 'd7a117cd-fc62-433b-b71b-4a49a81fe8e1', '44456d2d-9505-4b26-873c-c87e9978fefc', 3, 'Static Members and Shared Constants'),
        ('dd297d61-e66a-4f69-847a-5b91d65b2bb7', 'd7a117cd-fc62-433b-b71b-4a49a81fe8e1', 'b2c6eb06-d23b-4a9b-b476-30b3edb839ee', 4, 'Composition: Modules Contain Lessons'),
        ('82ded986-8bb1-4cad-8797-250684eb7fed', 'a3ac4440-fb25-4e11-aaaa-e1dddb90afec', '1c900a20-d8e2-4bbc-9dd5-8273c32aa95a', 0, 'Inheritance and Shared Behavior'),
        ('84816b3f-4766-4a6d-ad95-21517ec3c2e3', 'a3ac4440-fb25-4e11-aaaa-e1dddb90afec', '1ee46dcb-4221-41da-8b93-101e7ec74831', 1, 'Overriding and Polymorphism'),
        ('1bd3abe8-5901-41a8-8d58-a7550f94b00f', 'a3ac4440-fb25-4e11-aaaa-e1dddb90afec', '02ac1927-d0f6-4df4-af38-b72563350543', 2, 'Interfaces and Replaceable Implementations'),
        ('750d787e-b50a-4a13-a279-a5fd849fcdec', '5628e249-511f-4fcb-9e5f-2a8b0b0f4eb1', 'bc32af3e-70b3-4914-9eb7-625330234f3d', 0, 'ArrayList and Growing Lesson Lists'),
        ('f404e711-7b9a-4861-b63f-c1bb0c4682ff', '5628e249-511f-4fcb-9e5f-2a8b0b0f4eb1', 'dd842389-aecc-4cdd-9265-1433be04c822', 1, 'Set and Duplicate Completion Requests'),
        ('072173f8-679d-4901-a934-cb118e83e46e', '5628e249-511f-4fcb-9e5f-2a8b0b0f4eb1', '013270dc-787e-4210-9084-091ff80b2aed', 2, 'Map and Looking Up Lessons by ID'),
        ('d25068c4-9a01-4154-b6bd-ffd29b6eb040', '5628e249-511f-4fcb-9e5f-2a8b0b0f4eb1', 'e3fb86d5-b1fd-4c2f-8bdc-5330d2579dfb', 3, 'Generics and Reusable Type-Safe Code'),
        ('8cec9961-c6c2-4533-8550-1ecfa0f4b7c1', '51be1190-5117-4f5e-a2aa-4390c76bc56b', 'e38b62e3-b63f-45a8-ac0e-eefca1109819', 0, 'Parsing Text into Numbers'),
        ('4236748b-0bc6-4182-9f01-ae6d8be27b06', '51be1190-5117-4f5e-a2aa-4390c76bc56b', '01742ce9-5ebe-425e-a144-bca9ab54d5aa', 1, 'Catching Expected Exceptions'),
        ('09ae670d-7e12-46e1-9851-9932ef67b822', '51be1190-5117-4f5e-a2aa-4390c76bc56b', '8b78d09f-494f-4fa6-b8ee-e71d77dba02b', 2, 'Validation and Meaningful Error Messages'),
        ('3628bb38-91ba-4c1e-b666-75c438a690d9', '51be1190-5117-4f5e-a2aa-4390c76bc56b', '62a5a677-b180-43c8-a6d6-d8aa0e2e53be', 3, 'Reading and Writing a Text File'),
        ('3b5f75eb-c5b5-48d2-a197-9dc77cba0959', '51be1190-5117-4f5e-a2aa-4390c76bc56b', '99665789-f0e2-4db9-9ca5-9e4185ec1127', 4, 'Closing Resources with try-with-resources'),
        ('69c7bb5b-1315-4332-9520-94996f854ff3', '0f900efc-cafb-4b29-bb9e-eb306ac837e2', '61bbbcaa-1174-470d-9133-11b22848f2b0', 0, 'Design the Tracker Model with Stable IDs'),
        ('041e236c-e068-4704-a916-87385a703ae2', '0f900efc-cafb-4b29-bb9e-eb306ac837e2', '19c121d9-0162-4aec-8d22-dff29f8441dd', 1, 'Implement Completion and Progress Rules'),
        ('b151ea5c-8c66-4804-8b65-4e80bf1fdb19', '0f900efc-cafb-4b29-bb9e-eb306ac837e2', '901ed01b-658e-41d5-bc9f-e5fb70f43a27', 2, 'Save and Reload Completion IDs'),
        ('90ad5980-4e97-4401-9165-b3dbec5020ac', '0f900efc-cafb-4b29-bb9e-eb306ac837e2', '18c1efab-8284-4a16-8fc5-e215b8b1f11a', 3, 'Test, Explain, and Present the Tracker');

    START TRANSACTION;
    -- An existing UUID, not a potentially repeated title, identifies this demo.
    SELECT MAX(class_id) INTO v_course FROM course_modules
    WHERE module_id = 'dc20fddb-b01e-444a-9f83-5e98558463c5';
    IF v_course IS NULL THEN
        -- Refuse a partial/conflicting older import before creating another course.
        IF EXISTS (SELECT 1 FROM course_modules m JOIN java_demo_modules d ON m.module_id = d.module_id)
           OR EXISTS (SELECT 1 FROM module_items i JOIN java_demo_lessons d ON i.item_id = d.item_id OR i.lesson_id = d.lesson_id) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Some Java demo IDs already exist without the starting module. Review the existing data first.';
        END IF;
        INSERT INTO classes (`class`, class_category, teacher_id, start_date, end_date,
                             created_by, description, lesson_count, duration_hours)
        VALUES ('Java Foundations', 'Development', v_teacher, CURRENT_DATE,
                DATE_ADD(CURRENT_DATE, INTERVAL 90 DAY), v_teacher,
                'Learn Java step by step and build a learning tracker. Includes 10 modules, 40 full lessons, runnable examples, exercises, solutions, and ungraded checks.',
                40, 20);
        SET v_course = LAST_INSERT_ID();
    ELSEIF NOT EXISTS (SELECT 1 FROM classes WHERE class_id = v_course AND teacher_id = v_teacher) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'The existing Java demo course belongs to a different teacher. Nothing was changed.';
    END IF;

    IF EXISTS (SELECT 1 FROM course_modules m JOIN java_demo_modules d ON m.module_id = d.module_id WHERE m.class_id <> v_course) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A Java demo module ID already belongs to another course. Nothing was changed.';
    END IF;
    IF EXISTS (
        SELECT 1 FROM module_items i JOIN java_demo_lessons d ON i.item_id = d.item_id OR i.lesson_id = d.lesson_id
        WHERE i.item_id <> d.item_id OR i.class_id <> v_course OR i.kind <> 'LESSON'
           OR i.lesson_id IS NULL OR i.lesson_id <> d.lesson_id
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A Java demo lesson reference has conflicting existing data. Nothing was changed.';
    END IF;

    -- Insert missing rows only. Rerunning does not undo renamed/reordered content.
    INSERT INTO course_modules (module_id, class_id, name, position, created_by)
    SELECT d.module_id, v_course, d.name, d.position, v_teacher
    FROM java_demo_modules d
    WHERE NOT EXISTS (SELECT 1 FROM course_modules m WHERE m.module_id = d.module_id);

    INSERT INTO module_items (item_id, class_id, module_id, kind, lesson_id, assessment_id, position)
    SELECT d.item_id, v_course, d.module_id, 'LESSON', d.lesson_id, NULL, d.position
    FROM java_demo_lessons d
    WHERE NOT EXISTS (SELECT 1 FROM module_items i WHERE i.item_id = d.item_id);

    INSERT INTO student_classes (class_id, student_id)
    SELECT v_course, v_student
    WHERE NOT EXISTS (SELECT 1 FROM student_classes WHERE class_id = v_course AND student_id = v_student);
    COMMIT;
    DROP TEMPORARY TABLE java_demo_modules;
    DROP TEMPORARY TABLE java_demo_lessons;

    SELECT v_course AS java_course_id, v_teacher AS teacher_id, v_student AS student_id,
           (SELECT COUNT(*) FROM course_modules WHERE class_id = v_course) AS module_count,
           (SELECT COUNT(*) FROM module_items WHERE class_id = v_course AND kind = 'LESSON') AS lesson_count;
END$$
DELIMITER ;
CALL lms_insert_java_demo_v1();
DROP PROCEDURE lms_insert_java_demo_v1;
