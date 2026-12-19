package com.rev.lms.content.client;

import com.rev.lms.content.dto.response.AssessmentSummary;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

/** Fetches the same viewer-specific, key-free assessment summaries as the original module API. */
@Component
public class AssessmentServiceClient {
    private static final Set<String> PUBLICATION_STATUSES = Set.of("Draft", "Published", "Draft changes");
    private final AuthenticatedServiceClient requests;

    public AssessmentServiceClient(@Value("${lms.content.enrollment-service-url:http://127.0.0.1:8084}") String baseUrl) {
        requests = new AuthenticatedServiceClient(baseUrl, "Enrollment and Assessment Service");
    }

    /**
     * Contract: GET /api/v1/courses/{courseId}/assessments?editing={editing}.
     * The owning service must return only the authorized viewer's summaries, never answer keys,
     * classmates' attempts, or a draft snapshot to a published-content viewer.
     */
    public Map<Integer, AssessmentSummary> forCourse(int courseId, boolean editing, String token) {
        Map<Integer, AssessmentSummary> data = requests.getTyped(
                "/api/v1/courses/{courseId}/assessments?editing={editing}", token,
                new ParameterizedTypeReference<Map<Integer, AssessmentSummary>>() {}, courseId, editing);
        Map<Integer, AssessmentSummary> visible = new LinkedHashMap<>();
        for (var entry : data.entrySet()) {
            AssessmentSummary summary = entry.getValue();
            if (entry.getKey() == null || summary == null || summary.id() != entry.getKey()
                    || summary.id() < 1 || summary.courseId() != courseId
                    || summary.moduleId() == null || summary.moduleId().isBlank()
                    || summary.title() == null || summary.title().isBlank()
                    || summary.publicationStatus() == null
                    || !PUBLICATION_STATUSES.contains(summary.publicationStatus())) {
                throw requests.unavailable();
            }
            if (!summary.archived() && (editing || "Published".equals(summary.publicationStatus()))) {
                visible.put(entry.getKey(), summary);
            }
        }
        return visible;
    }
}
