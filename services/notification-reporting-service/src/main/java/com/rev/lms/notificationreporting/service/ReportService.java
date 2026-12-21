package com.rev.lms.notificationreporting.service;

import com.rev.lms.notificationreporting.dto.ReportSummaryResponse;
import com.rev.lms.notificationreporting.repository.NotificationRepository;
import com.rev.lms.notificationreporting.repository.ProcessedEventRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class ReportService {
    private final NotificationRepository notifications;
    private final ProcessedEventRepository processedEvents;
    private final MeterRegistry meterRegistry;
    private final NotificationDirectoryClient directory;
    private final com.rev.lms.notificationreporting.repository.NotificationAudienceRepository audiences;

    public ReportService(NotificationRepository notifications,
                         ProcessedEventRepository processedEvents,
                         MeterRegistry meterRegistry, NotificationDirectoryClient directory, com.rev.lms.notificationreporting.repository.NotificationAudienceRepository audiences) {
        this.notifications = notifications;
        this.processedEvents = processedEvents;
        this.meterRegistry = meterRegistry;
        this.directory = directory;
        this.audiences = audiences;
    }

    public ReportSummaryResponse summary(String token) {
        Map<String, Long> traffic = new HashMap<>();
        long totalRequests = 0;
        for (var meter : meterRegistry.find("http.server.requests").meters()) {
            if (meter instanceof Timer timer) {
                long count = timer.count();
                String method = meter.getId().getTag("method");
                String route = meter.getId().getTag("uri");
                if (count > 0) {
                    traffic.merge((method == null ? "UNKNOWN" : method) + " " +
                            (route == null ? "UNKNOWN" : route), count, Long::sum);
                    totalRequests += count;
                }
            }
        }
        List<ReportSummaryResponse.TrafficEndpoint> endpoints = traffic.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(entry -> {
                    int separator = entry.getKey().indexOf(' ');
                    return new ReportSummaryResponse.TrafficEndpoint(
                            separator < 0 ? "UNKNOWN" : entry.getKey().substring(0, separator),
                            separator < 0 ? "UNKNOWN" : entry.getKey().substring(separator + 1),
                            entry.getValue());
                })
                .toList();

        long notificationCount = notifications.count();
        var people = directory.people(token);
        var metrics = new ReportSummaryResponse.Metrics(people.size(),
                people.stream().filter(person -> "STUDENT".equals(person.role())).count(),
                people.stream().filter(person -> "TEACHER".equals(person.role())).count(),
                people.stream().filter(person -> "ADMIN".equals(person.role())).count(),
                directory.manageableCourses(token).size(), directory.enrollmentCount(token), directory.assessmentCount(token),
                directory.reviewCount(token), notificationCount,totalRequests);
        return new ReportSummaryResponse(metrics,endpoints,audiences.activity());
    }
}
