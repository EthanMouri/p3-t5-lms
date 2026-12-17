/** SQL identity/location for an assessment; rich question content remains in MongoDB. */
package com.rev.lms_backend.model;

public record AssessmentReference(
        int id,
        int courseId,
        String moduleId,
        String title,
        String description,
        boolean archived) {}
