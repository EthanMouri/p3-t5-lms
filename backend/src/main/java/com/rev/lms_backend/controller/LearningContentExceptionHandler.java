/** Returns readable domain errors from the learning-content controllers only. */
package com.rev.lms_backend.controller;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

/** Does not change other teammates' endpoint error handling. */
@RestControllerAdvice(assignableTypes = {CourseManagementController.class, LessonEditorController.class, ModuleContentController.class, AssessmentController.class, AssessmentManagementController.class, LessonCompletionController.class})
public class LearningContentExceptionHandler {
    /** Exposes deliberate status messages, not raw SQL/connection exception details. */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handle(ResponseStatusException error) {
        String message = error.getReason() == null ? "The request could not be completed." : error.getReason();
        return ResponseEntity.status(error.getStatusCode()).body(Map.of("message", message));
    }
    /** A database outage must not expose connection strings or SQL internals. */
    @ExceptionHandler({com.mongodb.MongoException.class, org.springframework.dao.DataAccessException.class})
    public ResponseEntity<Map<String,String>> databaseFailure(Exception error) {
        return ResponseEntity.status(503).body(Map.of("message","The database is unavailable. Check that MySQL and MongoDB are running and the initial setup files have been loaded."));
    }
}
