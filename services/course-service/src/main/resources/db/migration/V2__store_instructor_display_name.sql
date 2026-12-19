-- A display-only snapshot owned by Course Service (never a source of authorization).
-- Identity currently exposes only /api/auth/me. Persist the verified creator's display
-- name so anonymous and other authenticated viewers retain the original catalogue UI.
ALTER TABLE classes ADD COLUMN instructor_display_name VARCHAR(511) NULL;

-- Preserve the names of the original 25 synthetic development courses.
-- Match ID, title, and owner so unrelated or future courses cannot receive these names.
-- No query of identity_db or other service database is performed.

UPDATE classes SET instructor_display_name = 'Jordan Diaz'
 WHERE class_id = 1 AND teacher_id = 12 AND `class` = 'SQL: Relational Databases and Queries' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Mira Park'
 WHERE class_id = 2 AND teacher_id = 11 AND `class` = 'Java Foundations: From First Program to Learning Tracker' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Amara Singh'
 WHERE class_id = 3 AND teacher_id = 13 AND `class` = 'Python: Programming and Practical Automation' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Luca Clarke'
 WHERE class_id = 4 AND teacher_id = 14 AND `class` = 'Algebra: Equations, Functions, and Models' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Grace Okafor'
 WHERE class_id = 5 AND teacher_id = 15 AND `class` = 'Calculus: Change, Limits, and Accumulation' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Mateo Nguyen'
 WHERE class_id = 6 AND teacher_id = 16 AND `class` = 'Biology: Cells, Inheritance, and Living Systems' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Iris Walsh'
 WHERE class_id = 7 AND teacher_id = 17 AND `class` = 'Chemistry: Matter, Reactions, and Quantitative Thinking' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Samir Ibrahim'
 WHERE class_id = 8 AND teacher_id = 18 AND `class` = 'Music Theory: Reading, Hearing, and Building Music' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Elena Rossi'
 WHERE class_id = 9 AND teacher_id = 19 AND `class` = 'Accounting: Financial Statements and Business Records' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Kai Tan'
 WHERE class_id = 10 AND teacher_id = 20 AND `class` = 'Art History: Looking Closely Across Cultures' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Avery Patel'
 WHERE class_id = 11 AND teacher_id = 21 AND `class` = 'JavaScript: Interactive Programming for the Web' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Maya Morgan'
 WHERE class_id = 12 AND teacher_id = 22 AND `class` = 'HTML and CSS: Accessible, Responsive Pages' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Noah Brooks'
 WHERE class_id = 13 AND teacher_id = 23 AND `class` = 'Git and GitHub: Working Together on Code' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Leila Kim'
 WHERE class_id = 14 AND teacher_id = 24 AND `class` = 'Data Structures and Algorithms: From Lists to Graphs' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Owen Hassan'
 WHERE class_id = 15 AND teacher_id = 25 AND `class` = 'Computer Networking: How Devices Communicate' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Nadia Reed'
 WHERE class_id = 16 AND teacher_id = 26 AND `class` = 'Operating Systems: Processes, Memory, and Files' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Elias Silva'
 WHERE class_id = 17 AND teacher_id = 27 AND `class` = 'Discrete Mathematics: Logic, Counting, and Graphs' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Priya Park'
 WHERE class_id = 18 AND teacher_id = 28 AND `class` = 'Statistics: Reasoning with Data' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Theo Diaz'
 WHERE class_id = 19 AND teacher_id = 29 AND `class` = 'Geometry: Shapes, Proof, and Measurement' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Sofia Singh'
 WHERE class_id = 20 AND teacher_id = 30 AND `class` = 'Physics: Motion, Energy, and Waves' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Avery Patel'
 WHERE class_id = 21 AND teacher_id = 21 AND `class` = 'Astronomy: From the Night Sky to Galaxies' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Maya Morgan'
 WHERE class_id = 22 AND teacher_id = 22 AND `class` = 'Environmental Science: Systems, Evidence, and Choices' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Noah Brooks'
 WHERE class_id = 23 AND teacher_id = 23 AND `class` = 'World History: Cities, Exchange, and Empires to 1500' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Leila Kim'
 WHERE class_id = 24 AND teacher_id = 24 AND `class` = 'Creative Writing: Scenes, Voice, and Revision' AND instructor_display_name IS NULL;

UPDATE classes SET instructor_display_name = 'Owen Hassan'
 WHERE class_id = 25 AND teacher_id = 25 AND `class` = 'Photography: Light, Exposure, and Visual Stories' AND instructor_display_name IS NULL;
