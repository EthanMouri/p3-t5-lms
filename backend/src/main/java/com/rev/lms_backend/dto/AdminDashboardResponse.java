package com.rev.lms_backend.dto;

import java.time.Instant;
import java.util.List;

public record AdminDashboardResponse(
        Metrics metrics,
        List<TrafficEndpoint> trafficEndpoints,
        List<AuditEvent> auditEvents) {

    public record Metrics(
            long totalUsers,
            long students,
            long teachers,
            long admins,
            long classes,
            long enrollments,
            long assessments,
            long reviews,
            long notifications,
            long httpRequestsSinceStartup) {
    }

    public record TrafficEndpoint(String method, String route, long requestCount) {
    }

    public record AuditEvent(
            Instant occurredAt,
            String recordType,
            String recordId,
            String action,
            Integer actorId,
            String actorName,
            String summary) {
    }
}
