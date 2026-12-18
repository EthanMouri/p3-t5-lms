# Project 3 Database Reference

## identity_db (MySQL)

Stores user accounts, authentication information, and account security activity.

**`users`**: Stores the student, teacher, and administrator accounts.

- `user_id`: Unique ID of the user (primary key).
- `email`: Unique email address used to identify the account.
- `first_name`: User's first name.
- `lastname`: User's last name.
- `roles`: User's role: STUDENT, TEACHER, or ADMIN.
- `password`: Hashed password used to verify login credentials.
- `created_at`: Date the account was created.
- `created_by`: ID of the user who created the account.
- `updated_at`: Date the account was last updated.
- `modified_by`: ID of the user who last modified the account.
- `account_status`: Whether the account is ACTIVE or INACTIVE.
- `failed_login_attempts`: Number of failed login attempts recorded.
- `locked_until`: Time until which the account is temporarily locked.
- `version`: Record revision used to help prevent conflicting updates.

**`refresh_tokens`**: Stores refresh token records used to renew authentication sessions.

- `refresh_token_id`: Unique ID of the token record (primary key).
- `user_id`: ID of the user who owns the token.
- `token_hash`: Hash of the refresh token, not the original token.
- `created_at`: When the token was created.
- `expires_at`: When the token expires.
- `revoked`: Whether the token has been invalidated.

**`identity_audit_events`**: Records security and account management actions, such as account changes and login failures.

- `audit_event_id`: Unique ID of the audit record (primary key).
- `user_id`: ID of the user affected by the action.
- `actor_user_id`: ID of the user who performed the action.
- `event_type`: Type of action that occurred.
- `occurred_at`: When the action occurred.
- `details`: Additional information about the action, stored as JSON.

**`outbox_events`**: Stores outgoing identity events until they are published to Apache Kafka, allowing failed delivery to be retried.

- `event_id`: Unique ID of the event. (Primary key.)
- `aggregate_type`: Type of business entity involved, such as a course or user.
- `aggregate_id`: ID of the affected business entity.
- `event_type`: Action that occurred, such as a course being published.
- `payload`: Event information sent to other services.
- `status`: Whether the event is NEW or SENT.
- `created_at`: When the event was recorded.
- `sent_at`: When the event was published to Kafka, if applicable.

## course_db (MySQL)

Stores the course catalogue, teacher assignments, and course publication information.

**`classes`**: Stores general information about each course.

- `class_id`: Unique ID of the course (primary key).
- `class`: Course name.
- `class_category`: Subject or category of the course.
- `teacher_id`: ID of the teacher assigned to the course.
- `description`: Description of the course.
- `lesson_count`: Recorded number of lessons in the course.
- `duration_hours`: Estimated duration of the course in hours.
- `start_date`: Course start date.
- `end_date`: Course end date.
- `created_at`: Date the course was created.
- `created_by`: ID of the user who created the course.
- `updated_at`: Date the course was last updated.
- `modified_by`: ID of the user who last modified the course.
- `course_status`: Whether the course is DRAFT, PUBLISHED, or ARCHIVED.
- `level`: Difficulty level of the course.
- `published_at`: When the course was published.

**`outbox_events`**: Stores outgoing course events until they are published to Apache Kafka, allowing failed delivery to be retried.

- `event_id`: Unique ID of the event. (Primary key.)
- `aggregate_type`: Type of business entity involved, such as a course or user.
- `aggregate_id`: ID of the affected business entity.
- `event_type`: Action that occurred, such as a course being published.
- `payload`: Event information sent to other services.
- `status`: Whether the event is NEW or SENT.
- `created_at`: When the event was recorded.
- `sent_at`: When the event was published to Kafka, if applicable.

**`processed_events`**: Records incoming events already handled by the course service to prevent duplicate processing.

- `event_id`: ID of the incoming event.
- `consumer_name`: Name of the event handler that processed the event.
- `processed_at`: When the event was processed.

## content_db (MongoDB)

Stores course modules, lesson content, the ordering of course materials, and lesson completion records.

MongoDB uses collections and document fields instead of tables and columns.

**`course_modules`**: Organizes a course into modules or sections.

- `_id`: Unique MongoDB document ID.
- `module_id`: Unique ID of the module.
- `class_id`: ID of the course containing the module.
- `name`: Module name.
- `position`: Order of the module within the course.
- `created_by`: ID of the user who created the module.
- `created_at`: When the module was created.

**`module_items`**: Stores the lessons and assessments that belong to a module and their display order.

- `_id`: Unique MongoDB document ID.
- `item_id`: Unique ID of the module item.
- `class_id`: ID of the associated course.
- `module_id`: ID of the containing module.
- `kind`: Whether the item is a LESSON or ASSESSMENT.
- `lesson_id`: ID of the lesson, or null if the item is an assessment.
- `assessment_id`: ID of the assessment, or null if the item is a lesson.
- `position`: Order of the item within the module.

**`lessons_mongo`**: Stores lesson material, including separate editable and published versions.

- `_id`: Unique ID of the lesson.
- `schema_version`: Version of the document structure, retained in the original lesson data.
- `class_id`: ID of the course containing the lesson.
- `module_id`: ID of the module containing the lesson.
- `version`: Current revision of the lesson content.
- `draft`: Editable lesson content that teachers can change without affecting the published version.
- `published`: Published lesson content available to students, or null if unpublished.
- `created_at`: When the lesson was created.
- `created_by`: ID of the user who created the lesson.
- `modified_at`: When the lesson was last modified.
- `modified_by`: ID of the user who last modified the lesson.
- `deleted_at`: When the lesson was logically deleted, if applicable.

The `draft` and `published` objects contain:

- `name`: Lesson title.
- `learningObjectives`: List of learning goals.
- `description`: Main lesson explanation.
- `implementation`: Practical implementation details and examples.
- `practiceActivity`: Exercise for students to complete.
- `practiceSolution`: Solution to the exercise.
- `practiceQuestions`: Practice questions with IDs, prompts, answer options, and correct answer IDs.
- `videoUrl`: Link to the associated video.
- `realWorldExample`: Example of how the topic is used in practice.

Rich-text lesson sections contain `type` (content format) and `content` (nested formatted material). Practice question objects contain `id` (question ID), `prompt` (question text), `options` (answers with `id` and `text`), and `correctOptionId` (correct answer ID).

**`lesson_completion`**: Records lessons completed by individual students.

- `_id`: Unique MongoDB document ID.
- `user_id`: ID of the student who completed the lesson.
- `class_id`: ID of the associated course.
- `lesson_id`: ID of the completed lesson.
- `completed_at`: When the student completed the lesson.
- `created_at`: When the completion record was created.
- `created_by`: ID of the user who created the record.
- `modified_at`: When the record was last modified.
- `modified_by`: ID of the user who last modified the record.

**`course_references`**: Stores a local copy of course publication status so the Content Service does not need to query the Course Service's database directly.

- `_id`: Unique MongoDB document ID; the initial data uses the course ID.
- `class_id`: ID of the referenced course.
- `course_status`: Whether the course is DRAFT, PUBLISHED, or ARCHIVED.
- `synced_at`: When the local course information was last synchronized.

**`outbox_events`**: Stores outgoing content events until they are published to Apache Kafka, allowing failed delivery to be retried.

- `_id`: Unique MongoDB document ID.
- `event_id`: Unique ID of the event.
- `aggregate_type`: Type of business entity involved, such as a course or user.
- `aggregate_id`: ID of the affected business entity.
- `event_type`: Action that occurred, such as a course being published.
- `payload`: Event information sent to other services.
- `status`: Whether the event is NEW or SENT.
- `created_at`: When the event was recorded.
- `sent_at`: When the event was published to Kafka, if applicable.

**`processed_events`**: Records incoming events already handled by the content service to prevent duplicate processing.

- `_id`: Unique MongoDB document ID, automatically assigned if omitted.
- `event_id`: ID of the incoming event.
- `consumer_name`: Name of the event handler that processed the event.
- `processed_at`: When the event was processed.

## enrollment_assessment_db (MySQL)

Stores student enrollments, assessments, assessment attempts, and grades.

**`student_classes`**: Tracks which courses students have enrolled in and their enrollment status.

- `class_id`: ID of the course.
- `student_id`: ID of the enrolled student.
- `feedback_from_teacher`: Feedback from the teacher about the student.
- `enrollment_status`: Whether the enrollment is PENDING, CONFIRMED, REJECTED, or COMPLETED.
- `requested_at`: When enrollment was requested.
- `decided_at`: When enrollment was approved or rejected.
- `rejection_reason`: Reason the enrollment was rejected, if applicable.
- `completed_at`: When the student completed the course.

**`assessments`**: Stores basic assessment information and acts as the main relational reference for questions, attempts, content, and grades.

- `assessment_id`: Unique ID of the assessment (primary key).
- `class_id`: ID of the course containing the assessment.
- `name`: Assessment name.
- `description`: Assessment description.
- `module_id`: ID of the module containing the assessment.
- `created_at`: When the assessment was created.
- `created_by`: ID of the user who created the assessment.
- `modified_at`: When the assessment was last modified.
- `modified_by`: ID of the user who last modified the assessment.
- `deleted_at`: When the assessment was logically deleted, if applicable.

**`grades`**: Stores one recorded grade per student and assessment.

- `assessment_id`: ID of the graded assessment.
- `student_id`: ID of the student receiving the grade.
- `point_grade`: Number of points earned.
- `point_total`: Maximum possible points.
- `feedback`: Feedback associated with the grade.
- `submitted_at`: When the associated attempt was submitted.
- `attempt_id`: ID of the assessment attempt associated with the recorded grade.

**`assessment_questions`**: Stores individual assessment questions in a relational format.

- `assessment_id`: ID of the assessment containing the question.
- `question_id`: ID of the individual question.
- `prompt`: Question text.
- `position`: Order of the question within the assessment.

**`assessment_options`**: Stores the available answer options for individual assessment questions.

- `assessment_id`: ID of the assessment.
- `question_id`: ID of the question containing the option.
- `option_id`: ID of the individual answer option.
- `label`: Answer text displayed to the student.
- `position`: Display order of the answer option.
- `is_correct`: Whether the answer option is correct.

**`assessment_grade_events`**: Records attempts that have been processed for grading to help prevent the same attempt from being graded twice.

- `attempt_id`: Unique ID of the processed attempt (primary key).
- `assessment_id`: ID of the associated assessment.
- `student_id`: ID of the student.
- `created_at`: When the grade event record was created.
- `created_by`: ID of the user associated with creating the record.

**`assessment_content`**: Stores full editable and published assessment content using JSON columns, preserving the original MongoDB structure.

- `_id`: Original unique assessment document ID (primary key).
- `assessment_id`: ID of the associated assessment.
- `class_id`: ID of the containing course.
- `module_id`: ID of the containing module.
- `created_at`: When the content was created.
- `created_by`: ID of the user who created the content.
- `deleted_at`: When the content was logically deleted, if applicable.
- `version`: Current content revision.
- `modified_at`: When the content was last modified.
- `modified_by`: ID of the user who last modified the content.
- `draft`: Complete editable assessment content, stored as JSON.
- `published`: Complete published assessment content, stored as JSON.
- `draft_summary`: General information about the editable version without the full questions.
- `published_summary`: General information about the published version without the full questions.
- `published_version`: Revision number of the published version.
- `publication_status`: Whether the assessment is Draft, Published, or Draft changes.

The `draft` and `published` objects contain:

- `assessment_name`: Assessment title.
- `description`: Assessment description or instructions.
- `start_at`: When the assessment becomes available.
- `due_by`: Submission deadline.
- `time_limit_minutes`: Time limit for an individual attempt.
- `max_attempts`: Maximum permitted attempts.
- `fixed_questions`: Questions included in every attempt.
- `bank_enabled`: Whether questions can be selected from a question bank.
- `bank_draw_count`: Number of questions to select from the question bank.
- `bank_questions`: Pool of questions available for randomized selection.
- `question_count`: Total number of questions intended for the assessment.

Question objects include `id` (question ID), `prompt` (question text), `options` (each containing `id` and `label`), `correct_option_id` (correct answer ID), and `created_at`, `created_by`, `modified_at`, and `modified_by` (question creation and modification details). The summary objects contain the general assessment information without the fixed and bank question lists.

**`assessment_attempts`**: Stores individual student assessment attempts, their answers, and grading results.

- `_id`: Unique ID of the attempt (primary key).
- `request_id`: ID of the request that created the attempt, used to help prevent duplicate requests.
- `assessment_id`: ID of the attempted assessment.
- `class_id`: ID of the associated course.
- `module_id`: ID of the associated module.
- `student_id`: ID of the student taking the assessment.
- `title`: Assessment title associated with the attempt.
- `description`: Assessment description associated with the attempt.
- `status`: Whether the attempt is IN_PROGRESS or SUBMITTED.
- `started_at`: When the student began the attempt.
- `deadline_at`: When the individual attempt expires.
- `submitted_at`: When the attempt was submitted.
- `snapshot`: JSON copy of the assessment version and questions used in the attempt, preserving them if the teacher changes the assessment later.
- `answers`: JSON mapping question IDs to the student's selected answer IDs.
- `answer_revision`: Revision number of the saved answers.
- `earned_points`: Number of points earned on the attempt.
- `total_points`: Maximum possible points.
- `feedback`: Feedback provided for the attempt.
- `grade_synced`: Whether the attempt's grade has been synchronized with the grades table.
- `expired`: Whether the attempt expired.
- `graded_at`: When the attempt was graded.
- `created_at`: When the attempt record was created.
- `created_by`: ID of the user who created the attempt record.
- `modified_at`: When the attempt record was last modified.
- `modified_by`: ID of the user who last modified the record.
- `active_attempt_marker`: Automatically calculated value that prevents multiple simultaneous active attempts for the same student and assessment.

**`enrollment_saga_state`**: Tracks an enrollment operation involving multiple services, including its progress and recovery if a step fails.

- `saga_id`: Unique ID of the enrollment operation (primary key).
- `class_id`: ID of the course involved in the enrollment.
- `student_id`: ID of the student involved in the enrollment.
- `current_step`: Current step of the enrollment process.
- `saga_status`: Whether the operation is STARTED, COMPENSATING (reversing previous changes), COMPLETED, or FAILED.
- `failure_reason`: Reason the operation failed, if applicable.
- `created_at`: When the operation began.
- `updated_at`: When the operation was last updated.

**`outbox_events`**: Stores outgoing enrollment and assessment events until they are published to Apache Kafka, allowing failed delivery to be retried.

- `event_id`: Unique ID of the event. (Primary key.)
- `aggregate_type`: Type of business entity involved, such as a course or user.
- `aggregate_id`: ID of the affected business entity.
- `event_type`: Action that occurred, such as a course being published.
- `payload`: Event information sent to other services.
- `status`: Whether the event is NEW or SENT.
- `created_at`: When the event was recorded.
- `sent_at`: When the event was published to Kafka, if applicable.

**`processed_events`**: Records incoming events already handled by the enrollment and assessment service to prevent duplicate processing.

- `event_id`: ID of the incoming event.
- `consumer_name`: Name of the event handler that processed the event.
- `processed_at`: When the event was processed.

## review_db (MySQL)

Stores student course reviews, ratings, and eligibility to submit reviews.

**`reviews_from_students`**: Stores reviews and ratings submitted by students for courses.

- `user_id`: ID of the student submitting the review.
- `class_id`: ID of the course being reviewed.
- `rating`: Overall course rating from 1 to 5.
- `teacher_score`: Rating of the teacher.
- `content_score`: Rating of the course content.
- `pacing_score`: Rating of the course pacing.
- `review_text`: Written review provided by the student.
- `Likes`: Number of likes received by the review.
- `Dislikes`: Number of dislikes received by the review.
- `created_at`: Date the review was created.
- `modified_at`: Date the review was last modified.
- `moderation_status`: Whether the review is VISIBLE or HIDDEN.

**`review_eligibility`**: Records which students have completed a course and are eligible to submit a review.

- `class_id`: ID of the completed course.
- `user_id`: ID of the student who completed the course.
- `completed_at`: When the student completed the course.

**`outbox_events`**: Stores outgoing review events until they are published to Apache Kafka, allowing failed delivery to be retried.

- `event_id`: Unique ID of the event. (Primary key.)
- `aggregate_type`: Type of business entity involved, such as a course or user.
- `aggregate_id`: ID of the affected business entity.
- `event_type`: Action that occurred, such as a course being published.
- `payload`: Event information sent to other services.
- `status`: Whether the event is NEW or SENT.
- `created_at`: When the event was recorded.
- `sent_at`: When the event was published to Kafka, if applicable.

**`processed_events`**: Records incoming events already handled by the review service to prevent duplicate processing.

- `event_id`: ID of the incoming event.
- `consumer_name`: Name of the event handler that processed the event.
- `processed_at`: When the event was processed.

## notification_reporting_db (MySQL)

Stores notification messages, their recipients, and reporting metrics.

**`notifications`**: Stores notification messages generated by users or the system.

- `notification_id`: Unique ID of the notification (primary key).
- `title`: Notification title.
- `message`: Full notification message.
- `type`: Notification category: ASSESSMENT_SCORE, ENROLLMENT, ANNOUNCEMENT, COURSE_UPDATE, or REMINDER.
- `audience_type`: Intended audience: USER, CLASS, ROLE, or ALL.
- `target_user_id`: ID of the targeted user, if applicable.
- `target_class_id`: ID of the targeted course, if applicable.
- `target_role`: Targeted role: STUDENT, TEACHER, or ADMIN, if applicable.
- `created_by`: ID of the user who created the notification, or null for an automated notification.
- `created_at`: When the notification was created.
- `source_event_id`: ID of the incoming event that triggered the notification, used to help prevent duplicate notifications.

**`notification_recipients`**: Associates each notification with its individual recipients and tracks who has read it.

- `recipient_id`: Unique ID of the recipient record (primary key).
- `notification_id`: ID of the associated notification.
- `user_id`: ID of the recipient.
- `read_at`: When the recipient read the notification, or null if unread.

**`report_snapshots`**: Stores reporting metrics captured at a particular time for reports and dashboards.

- `report_snapshot_id`: Unique ID of the report snapshot (primary key).
- `metric_name`: Name of the captured metric.
- `metric_value`: Captured metric value, stored as JSON.
- `captured_at`: When the metric was captured.

**`outbox_events`**: Stores outgoing notification and reporting events until they are published to Apache Kafka, allowing failed delivery to be retried.

- `event_id`: Unique ID of the event. (Primary key.)
- `aggregate_type`: Type of business entity involved, such as a course or user.
- `aggregate_id`: ID of the affected business entity.
- `event_type`: Action that occurred, such as a course being published.
- `payload`: Event information sent to other services.
- `status`: Whether the event is NEW or SENT.
- `created_at`: When the event was recorded.
- `sent_at`: When the event was published to Kafka, if applicable.

**`processed_events`**: Records incoming events already handled by the notification and reporting service to prevent duplicate processing.

- `event_id`: ID of the incoming event.
- `consumer_name`: Name of the event handler that processed the event.
- `processed_at`: When the event was processed.

---

Each database is owned by its corresponding microservice. IDs that refer to another service's data are retained, but the services must communicate through APIs or events instead of directly querying one another's databases. The new event and saga tables support future service logic; creating them alone does not implement that logic.
