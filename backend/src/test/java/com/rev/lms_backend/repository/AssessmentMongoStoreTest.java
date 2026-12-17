package com.rev.lms_backend.repository;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class AssessmentMongoStoreTest {

    @Test
    void missingMongoConfigurationFailsClearlyAndCloseIsSafe() {
        AssessmentMongoStore store = new AssessmentMongoStore("");

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(ResponseStatusException.class,
                () -> store.collection("assessments_mongo")).getStatusCode());
        store.close();
    }

    @Test
    void configuredStoreCreatesCollectionsAndClosesItsClient() {
        AssessmentMongoStore store = new AssessmentMongoStore("mongodb://localhost:27017/lms_content");

        assertNotNull(store.collection("assessments_mongo"));
        store.close();
    }
}
