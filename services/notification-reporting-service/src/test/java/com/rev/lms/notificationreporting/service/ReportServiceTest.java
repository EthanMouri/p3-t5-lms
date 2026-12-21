package com.rev.lms.notificationreporting.service;
import com.rev.lms.notificationreporting.repository.*;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.*;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ReportServiceTest {
    @Test void countsLiveServiceDataAndReportsPendingAssessmentIntegration() {
        var notifications=mock(NotificationRepository.class);
        var processed=mock(ProcessedEventRepository.class);
        var directory=mock(NotificationDirectoryClient.class);
        var projection=mock(NotificationAudienceRepository.class);
        var metrics=new SimpleMeterRegistry();
        {
            metrics.timer("http.server.requests","method","GET","uri","/api/admin/dashboard").record(Duration.ofMillis(3));
            metrics.timer("http.server.requests","method","GET","uri","/api/admin/dashboard","status","200").record(Duration.ofMillis(2));
            metrics.timer("http.server.requests","method","GET","uri","/unused");
            metrics.timer("http.server.requests","method","POST").record(Duration.ofMillis(7));
            metrics.timer("http.server.requests","uri","/no-method").record(Duration.ofMillis(1));
            metrics.counter("http.server.requests","kind","counter").increment();
            when(notifications.count()).thenReturn(1597L);
            when(directory.enrollmentCount("token")).thenReturn(559L);
            when(directory.assessmentCount("token")).thenReturn(563L);
            when(directory.people("token")).thenReturn(List.of(new NotificationDirectoryClient.Person(1,"ADMIN"),
                new NotificationDirectoryClient.Person(11,"TEACHER"),new NotificationDirectoryClient.Person(31,"STUDENT")));
            when(directory.manageableCourses("token")).thenReturn(List.of(new NotificationDirectoryClient.Course(2,11,"PUBLISHED")));
            when(directory.reviewCount("token")).thenReturn(271L);
            var report=new ReportService(notifications,processed,metrics,directory,projection).summary("token");
            assertEquals(3,report.metrics().totalUsers());assertEquals(1,report.metrics().students());
            assertEquals(1,report.metrics().teachers());assertEquals(1,report.metrics().admins());
            assertEquals(559,report.metrics().enrollments());assertEquals(563L,report.metrics().assessments());
            assertEquals(271,report.metrics().reviews());assertEquals(1597,report.metrics().notifications());
            assertEquals(4,report.metrics().httpRequestsSinceStartup());
            assertEquals(2,report.trafficEndpoints().getFirst().requestCount());
            assertEquals("/api/admin/dashboard",report.trafficEndpoints().getFirst().route());
            assertTrue(report.trafficEndpoints().stream().anyMatch(e->e.method().equals("POST")&&e.route().equals("UNKNOWN")));
            assertTrue(report.trafficEndpoints().stream().anyMatch(e->e.method().equals("UNKNOWN")&&e.route().equals("/no-method")));
            assertFalse(report.trafficEndpoints().stream().anyMatch(e->e.route().equals("/unused")));
        }
    }
}
