package com.rev.lms_backend.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.rev.lms_backend.dto.AdminDashboardResponse;
import com.rev.lms_backend.dto.CreateNotifRequest;
import com.rev.lms_backend.dto.NotificationResponse;
import com.rev.lms_backend.dto.SentNotifResponse;
import com.rev.lms_backend.dto.UnreadCountResponse;
import com.rev.lms_backend.dto.CourseResponse;
import com.rev.lms_backend.dto.ReviewAverageDTO;
import com.rev.lms_backend.dto.ReviewDTO;
import com.rev.lms_backend.dto.ReviewReactionUpdate;
import com.rev.lms_backend.dto.request.*;
import com.rev.lms_backend.dto.response.*;
import com.rev.lms_backend.model.Review;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.UsersRepository;
import com.rev.lms_backend.service.*;
import java.security.Principal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

class RemainingControllersTest {
    private final Principal principal = () -> "person@example.com";

    @Test
    void authenticationEndpointsSetAndClearSessionCookie() {
        AuthService authService = mock(AuthService.class);
        UserService userService = mock(UserService.class);
        AuthController controller = new AuthController(authService, userService);
        RegisterRequest register = mock(RegisterRequest.class);
        LoginRequest login = mock(LoginRequest.class);
        RegisterResponse registered = mock(RegisterResponse.class);
        UserResponse user = mock(UserResponse.class);
        Authentication authentication = mock(Authentication.class);
        when(authService.register(register)).thenReturn(registered);
        when(authService.login(login)).thenReturn("signed-token");
        when(authentication.getName()).thenReturn("person@example.com");
        when(userService.getUserByEmail("person@example.com")).thenReturn(user);

        var registerResponse = controller.register(register);
        var loginResponse = controller.login(login);
        var profileResponse = controller.getProfile(authentication);
        var logoutResponse = controller.logout();

        assertEquals(HttpStatus.CREATED, registerResponse.getStatusCode());
        assertSame(registered, registerResponse.getBody());
        assertEquals(HttpStatus.OK, loginResponse.getStatusCode());
        assertTrue(loginResponse.getHeaders().getFirst(HttpHeaders.SET_COOKIE).contains("signed-token"));
        assertSame(user, profileResponse.getBody());
        assertTrue(logoutResponse.getHeaders().getFirst(HttpHeaders.SET_COOKIE).contains("Max-Age=0"));
    }

    @Test
    void adminAndClassEndpointsUsePrincipalIdentity() {
        AdminService admin = mock(AdminService.class);
        AdminController adminController = new AdminController(admin);
        AdminDashboardResponse dashboard = mock(AdminDashboardResponse.class);
        UserResponse created = mock(UserResponse.class);
        CreateAdminRequest request = mock(CreateAdminRequest.class);
        when(admin.getDashboard("person@example.com")).thenReturn(dashboard);
        when(admin.createAdmin("person@example.com", request)).thenReturn(created);
        assertSame(dashboard, adminController.getDashboard(principal));
        var response = adminController.createAdmin(principal, request);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertSame(created, response.getBody());

        ClassService classes = mock(ClassService.class);
        ClassController classController = new ClassController(classes);
        CourseResponse course = mock(CourseResponse.class);
        CreateClassRequest createClass = mock(CreateClassRequest.class);
        when(classes.getEnrolledCourses("person@example.com")).thenReturn(List.of(course));
        when(classes.getTeachingCourses("person@example.com")).thenReturn(List.of(course));
        when(classes.createClass("person@example.com", createClass)).thenReturn(course);
        assertEquals(List.of(course), classController.getEnrolledCourses(principal));
        assertEquals(List.of(course), classController.getTeachingCourses(principal));
        assertSame(course, classController.createClass(principal, createClass));
    }

    @Test
    void courseManagementAndLessonEditorMapRequestFieldsToServices() {
        CourseManagementService management = mock(CourseManagementService.class);
        CourseManagementController courseController = new CourseManagementController(management);
        ModuleNameRequest moduleName = new ModuleNameRequest("Module");
        ContentOrderRequest order = new ContentOrderRequest(List.of("first", "second"));
        MoveLessonRequest move = new MoveLessonRequest("source", "target", 1);
        ModuleSummary module = new ModuleSummary("module", "Module", 0, List.of());
        when(management.createModule(principal, 2, "Module")).thenReturn(module);
        assertSame(module, courseController.create(principal, 2, moduleName));
        courseController.rename(principal, 2, "module", moduleName);
        courseController.deleteModule(principal, 2, "module");
        courseController.moduleOrder(principal, 2, order);
        courseController.itemOrder(principal, 2, "module", order);
        courseController.move(principal, 2, "lesson", move);
        courseController.deleteLesson(principal, 2, "lesson");
        verify(management).reorderModules(principal, 2, order.ids());
        verify(management).reorderItems(principal, 2, "module", order.ids());
        verify(management).moveLesson(principal, 2, "lesson", "source", "target", 1);

        LessonEditorService editor = mock(LessonEditorService.class);
        LessonEditorController editorController = new LessonEditorController(editor);
        LessonEditorResponse lesson = mock(LessonEditorResponse.class);
        ModuleEditorContext context = mock(ModuleEditorContext.class);
        CreateLessonRequest create = new CreateLessonRequest(java.util.Map.of("name", "Lesson"), true);
        SaveLessonRequest save = new SaveLessonRequest(java.util.Map.of("name", "Saved"), false, 4);
        when(editor.load(principal, 2, "lesson")).thenReturn(lesson);
        when(editor.moduleContext(principal, 2, "module")).thenReturn(context);
        when(editor.create(principal, 2, "module", create.content(), true)).thenReturn(lesson);
        when(editor.save(principal, 2, "lesson", save.content(), false, 4)).thenReturn(lesson);
        assertSame(lesson, editorController.editor(principal, 2, "lesson"));
        assertSame(context, editorController.moduleContext(principal, 2, "module"));
        assertSame(lesson, editorController.create(principal, 2, "module", create));
        assertSame(lesson, editorController.save(principal, 2, "lesson", save));
    }

    @Test
    void reviewEndpointsDelegateMutationsAndReturnRequestedDeleteMessage() {
        ReviewService service = mock(ReviewService.class);
        ReviewController controller = new ReviewController(service);
        Review review = mock(Review.class);
        ReviewAverageDTO average = mock(ReviewAverageDTO.class);
        ReviewReactionUpdate reaction = mock(ReviewReactionUpdate.class);
        when(service.getReviewsForClass(2)).thenReturn(List.of());
        when(service.getAverageRating(2)).thenReturn(average);
        when(service.getReviewByStudentIdAndClassId(3, 2)).thenReturn(review);
        when(service.createReview(review)).thenReturn(review);
        when(service.updateReview(3, 2, review)).thenReturn(review);
        when(reaction.getPreviousReaction()).thenReturn("LIKE");
        when(reaction.getReaction()).thenReturn("LOVE");
        when(service.updateReviewReaction(3, 2, "LIKE", "LOVE")).thenReturn(review);

        assertTrue(controller.getReviewsByClassId(2).isEmpty());
        assertSame(average, controller.getAverageRating(2));
        assertSame(review, controller.getReviewByStudentIdAndClassId(3, 2));
        assertEquals(HttpStatus.CREATED, controller.createReview(review).getStatusCode());
        assertSame(review, controller.updateReview(3, 2, review));
        assertSame(review, controller.updateReviewReaction(3, 2, reaction));
        assertEquals("Delete review 9", controller.deleteReview(9));
    }

    @Test
    void notificationControllerResolvesCurrentUserAndRejectsMissingIdentity() {
        NotifService service = mock(NotifService.class);
        UsersRepository users = mock(UsersRepository.class);
        NotifController controller = new NotifController(service, users);
        Authentication authentication = mock(Authentication.class);
        Users user = new Users();
        when(authentication.getName()).thenReturn("person@example.com");
        when(users.findByEmail("person@example.com")).thenReturn(Optional.of(user));
        when(service.unreadCount(user)).thenReturn(2L);
        when(service.inbox(user)).thenReturn(List.of());
        when(service.sent(user)).thenReturn(List.of());
        CreateNotifRequest request = mock(CreateNotifRequest.class);
        SentNotifResponse sent = mock(SentNotifResponse.class);
        when(service.create(request, user)).thenReturn(sent);

        assertTrue(controller.inbox(authentication).isEmpty());
        assertEquals(2, controller.unreadCount(authentication).count());
        controller.markRead(5, authentication);
        controller.markAllRead(authentication);
        assertSame(sent, controller.create(request, authentication));
        assertTrue(controller.sent(authentication).isEmpty());
        controller.delete(5, authentication);

        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ResponseStatusException.class, () -> controller.inbox(null))
                        .getStatusCode());
        when(users.findByEmail("missing@example.com")).thenReturn(Optional.empty());
        when(authentication.getName()).thenReturn("missing@example.com");
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ResponseStatusException.class, () -> controller.inbox(authentication))
                        .getStatusCode());
    }

    @Test
    void completionEndpointReturnsTheUpdatedViewerState() {
        LessonCompletionService service = mock(LessonCompletionService.class);
        LessonCompletionController controller = new LessonCompletionController(service);
        when(service.set(principal, 2, "lesson", true)).thenReturn(true);

        assertEquals(java.util.Map.of("completed", true),
                controller.set(principal, 2, "lesson", new LessonCompletionRequest(true)));
        verify(service).set(principal, 2, "lesson", true);
    }
}
