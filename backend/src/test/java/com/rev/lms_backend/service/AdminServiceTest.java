package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rev.lms_backend.dto.request.CreateAdminRequest;
import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.ClassModel;
import com.rev.lms_backend.model.Notification;
import com.rev.lms_backend.model.Review;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.ClassRepository;
import com.rev.lms_backend.repository.NotifRepository;
import com.rev.lms_backend.repository.ReviewRepository;
import com.rev.lms_backend.repository.UsersRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class AdminServiceTest {

    private UsersRepository usersRepository;
    private ClassRepository classRepository;
    private ReviewRepository reviewRepository;
    private NotifRepository notifRepository;
    private JdbcTemplate jdbcTemplate;
    private PasswordEncoder passwordEncoder;
    private SimpleMeterRegistry meterRegistry;
    private AdminService adminService;

    @BeforeEach
    void setUp() {
        usersRepository = org.mockito.Mockito.mock(UsersRepository.class);
        classRepository = org.mockito.Mockito.mock(ClassRepository.class);
        reviewRepository = org.mockito.Mockito.mock(ReviewRepository.class);
        notifRepository = org.mockito.Mockito.mock(NotifRepository.class);
        jdbcTemplate = org.mockito.Mockito.mock(JdbcTemplate.class);
        passwordEncoder = org.mockito.Mockito.mock(PasswordEncoder.class);
        meterRegistry = new SimpleMeterRegistry();
        adminService = new AdminService(
                usersRepository,
                classRepository,
                reviewRepository,
                notifRepository,
                jdbcTemplate,
                passwordEncoder,
                meterRegistry);
    }

    @Test
    void dashboardRequiresAnAdministrator() {
        Users teacher = user(2, Roles.TEACHER, "Taylor", "Teacher");
        when(usersRepository.findByEmail("teacher@example.com")).thenReturn(Optional.of(teacher));

        assertThrows(
                ResponseStatusException.class,
                () -> adminService.getDashboard("teacher@example.com"));
    }

    @Test
    void missingAndNonAdminAccountsCannotUseAdminOperations() {
        when(usersRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class,
                () -> adminService.getDashboard("missing@example.com"));

        Users teacher = user(2, Roles.TEACHER, "Taylor", "Teacher");
        when(usersRepository.findByEmail("teacher@example.com")).thenReturn(Optional.of(teacher));
        assertThrows(ResponseStatusException.class,
                () -> adminService.createAdmin("teacher@example.com",
                        new CreateAdminRequest("New", "Admin", "new@example.com", "password")));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void duplicateAdminEmailIsRejectedWithoutEncodingOrSaving() {
        Users actor = user(1, Roles.ADMIN, "Avery", "Admin");
        when(usersRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(actor));
        when(usersRepository.existsByEmailIgnoreCase("existing@example.com")).thenReturn(true);

        var error = assertThrows(ResponseStatusException.class,
                () -> adminService.createAdmin("admin@example.com",
                        new CreateAdminRequest("Existing", "Admin",
                                " Existing@Example.com ", "password")));

        assertEquals(org.springframework.http.HttpStatus.CONFLICT, error.getStatusCode());
        verify(usersRepository, never()).save(any(Users.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void createAdminHashesPasswordAndRecordsCreator() {
        Users actor = user(1, Roles.ADMIN, "Avery", "Admin");
        when(usersRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(actor));
        when(usersRepository.existsByEmailIgnoreCase("newadmin@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Passw0rd!")).thenReturn("encoded-password");
        when(usersRepository.save(any(Users.class))).thenAnswer(invocation -> {
            Users saved = invocation.getArgument(0);
            saved.setUserId(8);
            return saved;
        });

        var response = adminService.createAdmin(
                "admin@example.com",
                new CreateAdminRequest("New", "Admin", " NewAdmin@Example.com ", "Passw0rd!"));

        assertEquals(8, response.userId());
        assertEquals("newadmin@example.com", response.email());
        assertEquals(Roles.ADMIN, response.role());
        var captor = org.mockito.ArgumentCaptor.forClass(Users.class);
        verify(usersRepository).save(captor.capture());
        assertEquals(Roles.ADMIN, captor.getValue().getRoles());
        assertEquals(1, captor.getValue().getCreatedBy());
        assertEquals("encoded-password", captor.getValue().getPassword());
    }

    @Test
    void dashboardCombinesMetricsTrafficAndAuditEvents() {
        Users admin = user(1, Roles.ADMIN, "Avery", "Admin");
        Users student = user(2, Roles.STUDENT, "Sam", "Student");
        student.setCreatedAt(LocalDate.of(2026, 1, 2));
        student.setCreatedBy(1);
        when(usersRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(usersRepository.findAll()).thenReturn(List.of(admin, student));

        ClassModel course = new ClassModel();
        course.setClassId(7);
        course.setClassName("Java Basics");
        course.setCreatedAt(LocalDate.of(2026, 1, 3));
        course.setCreatedBy(1);
        when(classRepository.findAll()).thenReturn(List.of(course));
        when(classRepository.count()).thenReturn(1L);

        Review review = new Review();
        review.setUserId(2);
        review.setClassId(7);
        review.setCreatedAt(LocalDate.of(2026, 1, 4));
        when(reviewRepository.findAll()).thenReturn(List.of(review));
        when(reviewRepository.count()).thenReturn(1L);

        Notification notification = new Notification(
                "Notice", "Message", null, null, 1);
        when(notifRepository.findAll()).thenReturn(List.of(notification));
        when(notifRepository.count()).thenReturn(1L);
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM student_classes", Long.class))
                .thenReturn(3L);
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM assessments", Long.class))
                .thenReturn(4L);
        meterRegistry.timer(
                "http.server.requests",
                "method", "GET",
                "uri", "/api/admin/dashboard",
                "status", "200").record(java.time.Duration.ofMillis(4));

        var response = adminService.getDashboard("admin@example.com");

        assertEquals(2, response.metrics().totalUsers());
        assertEquals(1, response.metrics().admins());
        assertEquals(3, response.metrics().enrollments());
        assertEquals(4, response.metrics().assessments());
        assertEquals(1, response.metrics().httpRequestsSinceStartup());
        assertEquals(1, response.trafficEndpoints().size());
        assertEquals(3, response.auditEvents().size());
        assertEquals("Sam Student", response.auditEvents().getFirst().actorName());
        assertEquals(Instant.parse("2026-01-04T00:00:00Z"),
                response.auditEvents().getFirst().occurredAt());
    }

    @Test
    void dashboardCountsCounterMetersAndUsesUnknownTagsWhenMissing() {
        Users admin = user(1, Roles.ADMIN, "Avery", "Admin");
        stubEmptyDashboard(admin);
        Counter.builder("http.server.requests").tag("method", " ").register(meterRegistry)
                .increment(2.4);

        var response = adminService.getDashboard("admin@example.com");

        assertEquals(2, response.metrics().httpRequestsSinceStartup());
        assertEquals(1, response.trafficEndpoints().size());
        assertEquals("UNKNOWN", response.trafficEndpoints().getFirst().method());
        assertEquals("UNKNOWN", response.trafficEndpoints().getFirst().route());
        assertEquals(2, response.trafficEndpoints().getFirst().requestCount());
    }

    @Test
    void dashboardIgnoresUnrelatedAndZeroCountMeters() {
        Users admin=user(1,Roles.ADMIN,"Avery","Admin");
        stubEmptyDashboard(admin);
        Counter.builder("unrelated.metric").register(meterRegistry).increment();
        Gauge.builder("http.server.requests",new AtomicInteger(2),AtomicInteger::get)
                .tag("method","GET").tag("uri","/gauge").register(meterRegistry);

        var response=adminService.getDashboard("admin@example.com");

        assertEquals(0,response.metrics().httpRequestsSinceStartup());
        assertTrue(response.trafficEndpoints().isEmpty());
    }

    @Test
    void auditEventsHandleMissingIdsAndUnknownActors() {
        Users admin=user(1,Roles.ADMIN,"Avery","Admin");
        Users noId=user(0,Roles.STUDENT,"No","Id");
        noId.setUserId(null);
        noId.setCreatedAt(LocalDate.of(2026,1,1));
        when(usersRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(usersRepository.findAll()).thenReturn(List.of(admin,noId));

        ClassModel noIdCourse=new ClassModel();
        noIdCourse.setClassName("Unidentified");
        noIdCourse.setCreatedAt(LocalDate.of(2026,1,2));
        when(classRepository.findAll()).thenReturn(List.of(noIdCourse));
        when(classRepository.count()).thenReturn(1L);

        Review unknownActor=new Review();
        unknownActor.setUserId(99);
        unknownActor.setClassId(77);
        unknownActor.setCreatedAt(LocalDate.of(2026,1,3));
        unknownActor.setModifiedAt(LocalDate.of(2026,1,4));
        when(reviewRepository.findAll()).thenReturn(List.of(unknownActor));
        when(notifRepository.findAll()).thenReturn(List.of());
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM student_classes",Long.class)).thenReturn(0L);
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM assessments",Long.class)).thenReturn(0L);

        var response=adminService.getDashboard("admin@example.com");

        assertEquals(4,response.auditEvents().size());
        assertTrue(response.auditEvents().stream().allMatch(event->event.actorName()==null));
        assertTrue(response.auditEvents().stream().anyMatch(event->event.summary().equals("Review for Class 77")));
    }

    @Test
    void dashboardRejectsNullCountQueryResults() {
        Users admin = user(1, Roles.ADMIN, "Avery", "Admin");
        stubEmptyDashboard(admin);
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM student_classes", Long.class))
                .thenReturn(null);

        assertThrows(IllegalStateException.class,
                () -> adminService.getDashboard("admin@example.com"));
    }

    private Users user(int id, Roles role, String firstName, String lastName) {
        Users user = new Users();
        user.setUserId(id);
        user.setEmail(role.name().toLowerCase() + "@example.com");
        user.setRoles(role);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        return user;
    }

    private void stubEmptyDashboard(Users admin) {
        when(usersRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(usersRepository.findAll()).thenReturn(List.of(admin));
        when(classRepository.findAll()).thenReturn(List.of());
        when(reviewRepository.findAll()).thenReturn(List.of());
        when(notifRepository.findAll()).thenReturn(List.of());
        when(classRepository.count()).thenReturn(0L);
        when(reviewRepository.count()).thenReturn(0L);
        when(notifRepository.count()).thenReturn(0L);
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM student_classes", Long.class))
                .thenReturn(0L);
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM assessments", Long.class))
                .thenReturn(0L);
    }
}
