/** One editable choice. New browser IDs are temporary; the server allocates persisted UUIDs. */
package com.rev.lms_backend.dto.request;

public record AssessmentOptionInput(String id, String label) {}
