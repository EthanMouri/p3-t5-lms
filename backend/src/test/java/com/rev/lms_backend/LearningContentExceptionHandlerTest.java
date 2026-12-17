package com.rev.lms_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.rev.lms_backend.controller.LearningContentExceptionHandler;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class LearningContentExceptionHandlerTest {

    private final LearningContentExceptionHandler handler = new LearningContentExceptionHandler();

    @Test
    void deliberateHttpErrorsRetainTheirStatusAndReason() {
        var response = handler.handle(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(Map.of("message", "Course not found"), response.getBody());
    }

    @Test
    void missingHttpErrorReasonUsesSafeFallbackMessage() {
        var response = handler.handle(new ResponseStatusException(HttpStatus.BAD_REQUEST));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(Map.of("message", "The request could not be completed."), response.getBody());
    }

    @Test
    void databaseErrorsReturnServiceUnavailableWithoutLeakingDetails() {
        var response = handler.databaseFailure(new RuntimeException("jdbc:mysql://private-host/db"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertFalse(response.getBody().get("message").contains("private-host"));
        assertEquals("The database is unavailable. Check that MySQL and MongoDB are running and the initial setup files have been loaded.",
                response.getBody().get("message"));
    }
}
