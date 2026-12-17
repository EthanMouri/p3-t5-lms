package com.rev.lms_backend.service;

import com.rev.lms_backend.dto.AdminDashboardResponse;
import com.rev.lms_backend.dto.AdminDashboardResponse.AuditEvent;
import com.rev.lms_backend.dto.AdminDashboardResponse.Metrics;
import com.rev.lms_backend.dto.AdminDashboardResponse.TrafficEndpoint;
import com.rev.lms_backend.dto.request.CreateAdminRequest;
import com.rev.lms_backend.dto.response.UserResponse;
import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.ClassModel;
import com.rev.lms_backend.model.Notification;
import com.rev.lms_backend.model.Review;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.ClassRepository;
import com.rev.lms_backend.repository.NotifRepository;
import com.rev.lms_backend.repository.ReviewRepository;
import com.rev.lms_backend.repository.UsersRepository;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Statistic;
import io.micrometer.core.instrument.Timer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminService {

    private static final String HTTP_REQUEST_METRIC = "http.server.requests";
    private static final int MAX_TRAFFIC_ENDPOINTS = 10;
    private static final int MAX_AUDIT_EVENTS = 100;

    private final UsersRepository usersRepository;
    private final ClassRepository classRepository;
    private final ReviewRepository reviewRepository;
    private final NotifRepository notifRepository;
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final MeterRegistry meterRegistry;

    public AdminService(
            UsersRepository usersRepository,
            ClassRepository classRepository,
            ReviewRepository reviewRepository,
            NotifRepository notifRepository,
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            MeterRegistry meterRegistry) {
        this.usersRepository = usersRepository;
        this.classRepository = classRepository;
        this.reviewRepository = reviewRepository;
        this.notifRepository = notifRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.meterRegistry = meterRegistry;
    }

    public AdminDashboardResponse getDashboard(String actorEmail) {
        requireAdmin(actorEmail);

        List<Users> users = usersRepository.findAll();
        List<ClassModel> classes = classRepository.findAll();
        List<Review> reviews = reviewRepository.findAll();
        List<Notification> notifications = notifRepository.findAll();
        TrafficSummary traffic = getTrafficSummary();

        long students = countUsersByRole(users, Roles.STUDENT);
        long teachers = countUsersByRole(users, Roles.TEACHER);
        long admins = countUsersByRole(users, Roles.ADMIN);
        Metrics metrics = new Metrics(
                users.size(),
                students,
                teachers,
                admins,
                classRepository.count(),
                countRows("SELECT COUNT(*) FROM student_classes"),
                countRows("SELECT COUNT(*) FROM assessments"),
                reviewRepository.count(),
                notifRepository.count(),
                traffic.totalRequests());

        return new AdminDashboardResponse(
                metrics,
                traffic.endpoints(),
                buildAuditEvents(users, classes, reviews, notifications));
    }

    public UserResponse createAdmin(String actorEmail, CreateAdminRequest request) {
        Users actor = requireAdmin(actorEmail);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (usersRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That email is already registered.");
        }

        Users admin = new Users();
        admin.setFirstName(request.firstName().trim());
        admin.setLastName(request.lastName().trim());
        admin.setEmail(email);
        admin.setRoles(Roles.ADMIN);
        admin.setPassword(passwordEncoder.encode(request.password()));
        admin.setCreatedBy(actor.getUserId());

        Users saved = usersRepository.save(admin);
        return new UserResponse(
                saved.getUserId(),
                saved.getEmail(),
                saved.getFirstName(),
                saved.getLastName(),
                saved.getRoles());
    }

    private Users requireAdmin(String email) {
        return usersRepository.findByEmail(email)
                .filter(user -> user.getRoles() == Roles.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Administrator access is required."));
    }

    private long countRows(String query) {
        Long count = jdbcTemplate.queryForObject(query, Long.class);
        if (count == null) {
            throw new IllegalStateException("Count query returned no result.");
        }
        return count;
    }

    private long countUsersByRole(List<Users> users, Roles role) {
        return users.stream().filter(user -> user.getRoles() == role).count();
    }

    private TrafficSummary getTrafficSummary() {
        Map<TrafficKey, Long> counts = new HashMap<>();
        long totalRequests = 0;

        for (Meter meter : meterRegistry.getMeters()) {
            if (!HTTP_REQUEST_METRIC.equals(meter.getId().getName())) {
                continue;
            }

            long requestCount = 0;
            if (meter instanceof Timer timer) {
                requestCount = timer.count();
            } else {
                for (var measurement : meter.measure()) {
                    if (measurement.getStatistic() == Statistic.COUNT) {
                        requestCount += Math.round(measurement.getValue());
                    }
                }
            }
            if (requestCount == 0) {
                continue;
            }

            String method = valueOrUnknown(meter.getId().getTag("method"));
            String route = valueOrUnknown(meter.getId().getTag("uri"));
            counts.merge(new TrafficKey(method, route), requestCount, Long::sum);
            totalRequests += requestCount;
        }

        List<TrafficEndpoint> endpoints = counts.entrySet().stream()
                .sorted(Map.Entry.<TrafficKey, Long>comparingByValue().reversed())
                .limit(MAX_TRAFFIC_ENDPOINTS)
                .map(entry -> new TrafficEndpoint(
                        entry.getKey().method(),
                        entry.getKey().route(),
                        entry.getValue()))
                .toList();
        return new TrafficSummary(totalRequests, endpoints);
    }

    private List<AuditEvent> buildAuditEvents(
            List<Users> users,
            List<ClassModel> classes,
            List<Review> reviews,
            List<Notification> notifications) {
        Map<Integer, Users> usersById = new HashMap<>();
        users.stream()
                .filter(user -> user.getUserId() != null)
                .forEach(user -> usersById.put(user.getUserId(), user));

        Map<Integer, String> classNamesById = new HashMap<>();
        classes.stream()
                .filter(course -> course.getClassId() != null)
                .forEach(course -> classNamesById.put(course.getClassId(), course.getClassName()));

        List<AuditEvent> events = new ArrayList<>();
        for (ClassModel course : classes) {
            addEvent(events, course.getCreatedAt(), "Class", idString(course.getClassId()), "Created",
                    course.getCreatedBy(), usersById, course.getClassName());
            addEvent(events, course.getUpdatedAt(), "Class", idString(course.getClassId()), "Modified",
                    course.getModifiedBy(), usersById, course.getClassName());
        }

        for (Users user : users) {
            String name = user.getFirstName() + " " + user.getLastName();
            addEvent(events, user.getCreatedAt(), "User", idString(user.getUserId()), "Created",
                    user.getCreatedBy(), usersById, name);
            addEvent(events, user.getUpdatedAt(), "User", idString(user.getUserId()), "Modified",
                    user.getModifiedBy(), usersById, name);
        }

        for (Review review : reviews) {
            String className = classNamesById.getOrDefault(
                    review.getClassId(), "Class " + review.getClassId());
            String summary = "Review for " + className;
            String reviewId = review.getUserId() + "/" + review.getClassId();
            addEvent(events, review.getCreatedAt(), "Review", reviewId, "Created",
                    review.getUserId(), usersById, summary);
            addEvent(events, review.getModifiedAt(), "Review", reviewId, "Modified",
                    null, usersById, summary);
        }

        for (Notification notification : notifications) {
            addEvent(events, notification.getCreatedAt(), "Notification",
                    idString(notification.getId()),
                    "Created", notification.getCreatedBy(), usersById, notification.getTitle());
        }

        return events.stream()
                .sorted(Comparator.comparing(AuditEvent::occurredAt).reversed())
                .limit(MAX_AUDIT_EVENTS)
                .toList();
    }

    private void addEvent(
            List<AuditEvent> events,
            LocalDate date,
            String recordType,
            String recordId,
            String action,
            Integer actorId,
            Map<Integer, Users> usersById,
            String summary) {
        if (date != null) {
            addEvent(events, date.atStartOfDay().toInstant(ZoneOffset.UTC), recordType,
                    recordId, action, actorId, usersById, summary);
        }
    }

    private void addEvent(
            List<AuditEvent> events,
            Instant occurredAt,
            String recordType,
            String recordId,
            String action,
            Integer actorId,
            Map<Integer, Users> usersById,
            String summary) {
        if (occurredAt != null) {
            Users actor = actorId == null ? null : usersById.get(actorId);
            String actorName = actor == null
                    ? null
                    : actor.getFirstName() + " " + actor.getLastName();
            events.add(new AuditEvent(
                    occurredAt,
                    recordType,
                    recordId,
                    action,
                    actorId,
                    actorName,
                    summary));
        }
    }

    private String valueOrUnknown(String value) {
        return value == null || value.isBlank() ? "UNKNOWN" : value;
    }

    private String idString(Integer id) {
        return id == null ? null : id.toString();
    }

    private record TrafficKey(String method, String route) {
    }

    private record TrafficSummary(long totalRequests, List<TrafficEndpoint> endpoints) {
    }
}
