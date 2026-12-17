-- MySQL fixture for GET /api/reviews/991001.
-- Uses reserved high IDs; rerunning this script refreshes only these fixture rows.
-- Test-only bcrypt hash; do not use these credentials outside local development.

INSERT INTO `users`
    (`user_id`, `email`, `first_name`, `lastname`, `roles`, `password`, `created_at`)
VALUES
    (990001, 'review-test-teacher@example.test', 'Taylor', 'Teacher', 'TEACHER',
        '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', CURRENT_DATE),
    (990002, 'review-test-student1@example.test', 'Alex', 'Student', 'STUDENT',
        '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', CURRENT_DATE),
    (990003, 'review-test-student2@example.test', 'Jordan', 'Student', 'STUDENT',
        '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', CURRENT_DATE),
    (990004, 'review-test-student3@example.test', 'Casey', 'Student', 'STUDENT',
        '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', CURRENT_DATE),
    (990005, 'review-test-student4@example.test', 'Morgan', 'Student', 'STUDENT',
        '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', CURRENT_DATE)
ON DUPLICATE KEY UPDATE
    `email` = VALUES(`email`),
    `first_name` = VALUES(`first_name`),
    `lastname` = VALUES(`lastname`),
    `roles` = VALUES(`roles`),
    `password` = VALUES(`password`),
    `created_at` = VALUES(`created_at`);

INSERT INTO `classes`
    (`class_id`, `class`, `class_category`, `teacher_id`, `start_date`, `end_date`, `created_at`, `created_by`)
VALUES
    (991001, 'Review Endpoint Test Class', 'Review Endpoint Test', 990001,
        '2026-01-01', '2026-12-31', CURRENT_DATE, 990001),
    (991002, 'Review Endpoint Same-Category Class', 'Review Endpoint Test', 990001,
        '2026-01-01', '2026-12-31', CURRENT_DATE, 990001),
    (991003, 'Review Endpoint Other-Category Class', 'Other Test Category', 990001,
        '2026-01-01', '2026-12-31', CURRENT_DATE, 990001)
ON DUPLICATE KEY UPDATE
    `class` = VALUES(`class`),
    `class_category` = VALUES(`class_category`),
    `teacher_id` = VALUES(`teacher_id`),
    `start_date` = VALUES(`start_date`),
    `end_date` = VALUES(`end_date`),
    `created_at` = VALUES(`created_at`),
    `created_by` = VALUES(`created_by`);

INSERT INTO `reviews_from_students`
    (`user_id`, `class_id`, `rating`, `teacher_score`, `content_score`, `pacing_score`,
     `review_text`, `Likes`, `Dislikes`, `created_at`)
VALUES
    (990002, 991001, 5, 5, 5, 4, 'Clear explanations and useful examples.', 3, 0, CURRENT_DATE),
    (990003, 991001, 4, 5, 4, 3, 'Great class; a little more practice time would help.', 1, 0, CURRENT_DATE),
    (990004, 991002, 4, 4, 5, 4, 'Helpful material in the related class.', 0, 1, CURRENT_DATE),
    (990005, 991003, 3, 3, 4, 2, 'This review is in a different category.', 0, 0, CURRENT_DATE)
ON DUPLICATE KEY UPDATE
    `rating` = VALUES(`rating`),
    `teacher_score` = VALUES(`teacher_score`),
    `content_score` = VALUES(`content_score`),
    `pacing_score` = VALUES(`pacing_score`),
    `review_text` = VALUES(`review_text`),
    `Likes` = VALUES(`Likes`),
    `Dislikes` = VALUES(`Dislikes`),
    `created_at` = VALUES(`created_at`);

-- The current repository query matches the requested class's category, so this URL
-- returns the two reviews for class 991001 plus the same-category class 991002 review.
-- The review for class 991003 should not be included.
