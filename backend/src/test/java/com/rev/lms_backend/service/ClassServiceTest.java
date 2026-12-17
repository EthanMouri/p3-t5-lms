package com.rev.lms_backend.service;

import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.ClassModel;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.ClassRepository;
import com.rev.lms_backend.repository.UsersRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import com.rev.lms_backend.dto.request.CreateClassRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClassServiceTest {

    private ClassRepository classRepository;
    private UsersRepository usersRepository;
    private ClassService classService;

    @BeforeEach
    void setUp() {
        classRepository = mock(ClassRepository.class);
        usersRepository = mock(UsersRepository.class);
        classService = new ClassService(classRepository, usersRepository);
    }

    @Test
    void getEnrolledCoursesReturnsOnlyCoursesForTheAuthenticatedStudent() {
        Users student = user(1, Roles.STUDENT, "Sam", "Student");
        Users teacher = user(2, Roles.TEACHER, "Taylor", "Teacher");
        ClassModel enrolledClass = new ClassModel();
        enrolledClass.setClassId(42);
        enrolledClass.setClassName("Java Basics");
        enrolledClass.setDescription("Learn Java");
        enrolledClass.setClassCategory("Development");
        enrolledClass.setTeacherId(2);
        enrolledClass.setLessonCount(12);
        enrolledClass.setDurationHours(8);
        enrolledClass.setStartDate(LocalDate.of(2026, 1, 1));
        enrolledClass.setEndDate(LocalDate.of(2027, 1, 1));

        when(usersRepository.findByEmail("student@example.com")).thenReturn(Optional.of(student));
        when(classRepository.findEnrolledClassesByStudentId(1)).thenReturn(List.of(enrolledClass));
        when(usersRepository.findAllById(List.of(2))).thenReturn(List.of(teacher));

        var result = classService.getEnrolledCourses("student@example.com");

        assertEquals(1, result.size());
        assertEquals(42, result.getFirst().id());
        assertEquals("Java Basics", result.getFirst().title());
        assertEquals("Learn Java", result.getFirst().description());
        assertEquals(12, result.getFirst().lessons());
        assertEquals(8, result.getFirst().durationHours());
        assertEquals("Taylor Teacher", result.getFirst().instructor());
        verify(classRepository).findEnrolledClassesByStudentId(1);
    }

    @Test
    void getEnrolledCoursesRejectsNonStudentUsers() {
        Users teacher = user(2, Roles.TEACHER, "Taylor", "Teacher");
        when(usersRepository.findByEmail("teacher@example.com")).thenReturn(Optional.of(teacher));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> classService.getEnrolledCourses("teacher@example.com"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(classRepository, never()).findEnrolledClassesByStudentId(2);
    }

    @Test
    void getTeachingCoursesReturnsCoursesAssignedToTheAuthenticatedTeacher() {
        Users teacher = user(2, Roles.TEACHER, "Taylor", "Teacher");
        ClassModel taughtClass = new ClassModel();
        taughtClass.setClassId(42);
        taughtClass.setClassName("Java Basics");
        taughtClass.setClassCategory("Development");
        taughtClass.setTeacherId(2);
        taughtClass.setLessonCount(12);
        taughtClass.setDurationHours(8);
        taughtClass.setStartDate(LocalDate.of(2026, 1, 1));
        taughtClass.setEndDate(LocalDate.of(2027, 1, 1));
        when(usersRepository.findByEmail("teacher@example.com")).thenReturn(Optional.of(teacher));
        when(classRepository.findByTeacherId(2)).thenReturn(List.of(taughtClass));

        var result = classService.getTeachingCourses("teacher@example.com");

        assertEquals(1, result.size());
        assertEquals(42, result.getFirst().id());
        assertEquals("Java Basics", result.getFirst().title());
        assertEquals("Taylor Teacher", result.getFirst().instructor());
        verify(classRepository).findByTeacherId(2);
    }

    @Test
    void getTeachingCoursesRejectsNonTeacherUsers() {
        Users student = user(1, Roles.STUDENT, "Sam", "Student");
        when(usersRepository.findByEmail("student@example.com")).thenReturn(Optional.of(student));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> classService.getTeachingCourses("student@example.com"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(classRepository, never()).findByTeacherId(1);
    }

    @Test
    void enrolledCoursesDeduplicateTeacherLookupsAndMarkExpiredCoursesInactive() {
        Users student = user(1, Roles.STUDENT, "Sam", "Student");
        Users teacher = user(2, Roles.TEACHER, "Taylor", "Teacher");
        ClassModel current = course(41, 2, LocalDate.now().plusDays(1));
        ClassModel expired = course(42, 2, LocalDate.now().minusDays(1));
        when(usersRepository.findByEmail("student@example.com")).thenReturn(Optional.of(student));
        when(classRepository.findEnrolledClassesByStudentId(1)).thenReturn(List.of(current, expired));
        when(usersRepository.findAllById(List.of(2))).thenReturn(List.of(teacher));

        var result = classService.getEnrolledCourses("student@example.com");

        assertEquals(2, result.size());
        assertTrue(result.getFirst().isActive());
        assertFalse(result.get(1).isActive());
        verify(usersRepository).findAllById(List.of(2));
    }

    @Test
    void enrolledCourseWithoutAResolvedTeacherFailsClearly() {
        Users student = user(1, Roles.STUDENT, "Sam", "Student");
        when(usersRepository.findByEmail("student@example.com")).thenReturn(Optional.of(student));
        when(classRepository.findEnrolledClassesByStudentId(1))
                .thenReturn(List.of(course(41, 2, LocalDate.now().plusDays(1))));
        when(usersRepository.findAllById(List.of(2))).thenReturn(List.of());

        assertThrows(IllegalStateException.class,
                () -> classService.getEnrolledCourses("student@example.com"));
    }

    @Test
    void createClassAllowsTeachersAndAdminsAndSetsServerOwnedFields() {
        CreateClassRequest request = new CreateClassRequest(
                "Course", "Description", "Science", 4, 8,
                LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1));
        for (Roles role : List.of(Roles.TEACHER, Roles.ADMIN)) {
            Users creator = user(9, role, "Taylor", "Creator");
            when(usersRepository.findByEmail("creator@example.com")).thenReturn(Optional.of(creator));
            when(classRepository.save(org.mockito.ArgumentMatchers.any(ClassModel.class)))
                    .thenAnswer(call -> {
                        ClassModel saved = call.getArgument(0);
                        saved.setClassId(90);
                        return saved;
                    });

            var result = classService.createClass("creator@example.com", request);

            assertEquals("Course", result.title());
            assertEquals("Taylor Creator", result.instructor());
            assertEquals(4, result.lessons());
            assertEquals(9, classRepositoryArgument().getTeacherId());
        }
    }

    @Test
    void classCreationRejectsUnauthorizedCreatorsAndInvertedDates() {
        CreateClassRequest request = new CreateClassRequest(
                "Course", "Description", "Science", 4, 8,
                LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1));
        when(usersRepository.findByEmail("student@example.com"))
                .thenReturn(Optional.of(user(1, Roles.STUDENT, "Sam", "Student")));
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class,
                        () -> classService.createClass("student@example.com", request))
                        .getStatusCode());

        when(usersRepository.findByEmail("teacher@example.com"))
                .thenReturn(Optional.of(user(2, Roles.TEACHER, "Taylor", "Teacher")));
        CreateClassRequest invalidDates = new CreateClassRequest(
                "Course", "Description", "Science", 4, 8,
                LocalDate.of(2027, 1, 1), LocalDate.of(2026, 1, 1));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> classService.createClass("teacher@example.com", invalidDates))
                        .getStatusCode());
        verify(classRepository, org.mockito.Mockito.never())
                .save(org.mockito.ArgumentMatchers.any(ClassModel.class));
    }

    @Test
    void missingUsersAreForbiddenForEnrolledAndTeachingLists() {
        when(usersRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(
                ResponseStatusException.class,
                () -> classService.getEnrolledCourses("missing@example.com")).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(
                ResponseStatusException.class,
                () -> classService.getTeachingCourses("missing@example.com")).getStatusCode());
    }

    private ClassModel classRepositoryArgument() {
        var captor = org.mockito.ArgumentCaptor.forClass(ClassModel.class);
        org.mockito.Mockito.verify(classRepository, org.mockito.Mockito.atLeastOnce())
                .save(captor.capture());
        return captor.getValue();
    }

    private ClassModel course(int id, int teacherId, LocalDate end) {
        ClassModel course = new ClassModel();
        course.setClassId(id);
        course.setClassName("Course " + id);
        course.setClassCategory("Science");
        course.setTeacherId(teacherId);
        course.setLessonCount(3);
        course.setDurationHours(4);
        course.setStartDate(LocalDate.now().minusDays(1));
        course.setEndDate(end);
        return course;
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
}
