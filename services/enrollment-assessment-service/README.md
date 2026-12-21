# Enrollment & Assessment Service (M4)

Project 3 implementation based on repository main at be0f462. Uses the team's existing MySQL
`enrollment_assessment_db` schema and JSON snapshot columns, not the monolith, another service's database,
or the draft HLD's PostgreSQL design. The original P2 API remains compatible.

## Run locally

Follow the root README to start MySQL, MongoDB, Kafka, config server, identity, course, content, gateway and frontend.
Restart the enrollment-assessment service (8084), course (8082), review (8085), content (8083) and gateway (8080)
after applying this change. Re-run the existing development Kafka topic creation script if necessary.
No automatic database reset is needed for the existing P3 schema and seed data.
The service authenticates using Identity's signed JWT, checks course ownership via Course Service,
and validates module/lesson identities via Content Service. Enrollment state and attempt snapshots are service-owned.

## API

All requests except actuator require authentication. Browser sessions retain cookie authentication.
The existing service starts attempts before submission to preserve timed attempts, autosave and immutable snapshots.

| Method | Path | Behavior |
|---|---|---|
| POST | /api/v1/courses/{course}/enrollments | 202, PENDING; duplicate 409 |
| GET | /api/v1/enrollments/{course-student} | Caller-owned status (administrator can read any) |
| GET | /api/v1/courses/{course}/enrollments/me | Signed-in student's status; 404 if absent |
| GET | /api/classes/enrolled | Confirmed/completed courses from published catalog |
| GET | /api/v1/courses/{course}/assessments?editing=false | Viewer-specific summaries |
| POST | /api/v1/courses/{course}/assessments | Create; body contains moduleId and assessment (same fields as editor save) |
| GET / POST | /api/v1/assessments/courses/{course}/modules/{module}[/editor] | Editor context / creation |
| GET / PUT / DELETE | /api/v1/assessments/{id} | Detail/author update/archive |
| GET | /api/v1/assessments/{id}/editor | Manager-only draft and key |
| GET | /api/v1/assessments/{id}/preview | Manager preview, no attempt |
| POST | /api/v1/assessments/{id}/questions/ai-draft | Draft from published lesson; body lessonId and count |
| POST | /api/v1/assessments/{id}/attempts | Reserve attempt with requestId UUID |
| GET | /api/v1/assessments/{id}/attempts/{attemptId} | Owned attempt |
| PUT | /api/v1/assessments/{id}/attempts/{attemptId}/answers | Autosave with revision |
| POST | /api/v1/assessments/{id}/attempts/{attemptId}/submit | Grade with revision |
| GET | /api/v1/assessments/{id}/students | Manager roster |
| PUT | /api/v1/assessments/{id}/feedback | Manager feedback |
| PUT | /api/v1/assessments/{id}/location | Move assessment reference |

A course-student pair is the stable public enrollment identifier because the current database uses
a composite primary key. The saga has a separate UUID. British-spelling enrollment endpoints are aliases.
A rejected request is retained and another request for the same pair returns 409 (including a timeout).

## Kafka

Use the **American-spelling** topic names in the checked-in development topic script:
- lms.saga.enrollment.commands: ValidateCourse (key enrollmentId)
- lms.saga.enrollment.replies: CourseValidated / CourseRejected
- lms.enrollment.events: EnrollmentRequested / Confirmed / Rejected / Completed (key learnerId)
- lms.assessment.events: AssessmentGraded (key learnerId); AssessmentLinked / AssessmentUnlinked (key courseId)
- lms.content.events: CourseCompleted (key learnerId)
- lms.course.events: CourseArchived (key courseId)

Outbox rows share the transaction with enrollment state, grade events and assessment reference changes.
The relay retries unsent records, consumers use idempotent updates/processed IDs and Kafka DLTs.
Content owns module-reference projection, so creation, archive and movement can take a short time to appear.
The service rejects pending requests after 60 seconds. Late replies cannot change a terminal decision.
The existing course ownership check uses the authenticated actor, not user IDs in a browser payload.

## AI configuration
Default: LMS_AI_STUB=true and LMS_AI_MODEL=none (deterministic demonstration questions, no provider calls).
To enable Spring AI ChatClient with an OpenAI-compatible model, set LMS_AI_STUB=false, LMS_AI_MODEL=openai,
LMS_AI_BASE_URL, LMS_AI_API_KEY and LMS_AI_MODEL_NAME before starting service; a local provider can be used.
Do not commit keys. The model input is capped at 8,000 characters, generation is bounded to five workers
and 15 seconds, and invalid/unavailable outputs return 503. Drafts never publish automatically.
Save a trainer assessment as a draft before generating; enter a published lesson UUID from the same course,
review questions, then explicitly publish. Unsaved edits should be saved before generation.

## Verification
Run from repository root (Windows PowerShell):
```powershell
.\mvnw.cmd -pl services/enrollment-assessment-service -am test
.\mvnw.cmd -pl services/content-service,services/course-service,services/review-service,platform/api-gateway -am test
cd frontend
npm ci
npm run build
npm test
```

Manual smoke checks:
1. Sign in as student, choose a course not yet enrolled, expect PENDING then CONFIRMED. Duplicate must return 409.
2. Use a draft or nonexistent course ID, expect REJECTED. Another student cannot read the first student's status.
3. As course-owning teacher, create a draft in a valid module; reload after Kafka propagation. Generate AI draft
   from a published lesson and verify only manager sees question keys. Publish.
4. As confirmed learner, test before opening, within window, after due; run a submission, inspect score,
   reload and verify attempts persist. Attempt limit is configurable per assessment (default 3).
5. As teacher, view roster and leave feedback on a submitted attempt. Check student's grade notification.
6. Mark last content lesson completed; check enrollment becomes COMPLETED. Confirm other users cannot access
   another learner's answers or non-owned teacher authoring.
7. Stop Kafka briefly; request enrollment, resume Kafka, verify outbox recovery or timeout rejection.

## Known validation gaps
This change has not been compiled or run in this environment: Maven distribution downloads are blocked and
only a Java runtime (not JDK 25) is installed. JUnit rule/publication tests and enrollment tests are included,
but must be run on the team machine. No claim of 95% coverage, distributed load or E2E certification.
The current Identity API does not expose teacher-readable student profiles; roster uses stable student IDs
rather than reaching across DB boundaries for names/email. The current seed and module references are kept.
Deployment remains the repository's existing local service script model, not a full redesign of platform infrastructure.
