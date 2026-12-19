package com.rev.lms.content.controller;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

/** Preserve the frontend's error.message field and do not disclose infrastructure details. */
@RestControllerAdvice(basePackages = "com.rev.lms.content.controller")
public class LearningContentExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handle(ResponseStatusException error) {
        String message = error.getReason() == null ? "The request could not be completed." : error.getReason();
        return ResponseEntity.status(error.getStatusCode()).body(Map.of("message", message));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, String>> invalidRequest(Exception error) {
        return ResponseEntity.badRequest().body(Map.of("message", "Invalid request data."));
    }

    @ExceptionHandler({com.mongodb.MongoException.class, org.springframework.dao.DataAccessException.class,
            org.springframework.transaction.TransactionException.class})
    public ResponseEntity<Map<String, String>> databaseFailure(Exception error) {
        return ResponseEntity.status(503).body(Map.of("message", "The content database is unavailable. Try again shortly."));
    }
}
