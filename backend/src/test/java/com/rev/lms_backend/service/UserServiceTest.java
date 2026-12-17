package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.UsersRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

class UserServiceTest {

    @Test
    void mapsTheFoundUserToAResponse() {
        UsersRepository users = mock(UsersRepository.class);
        UserService service = new UserService(users);
        Users user = new Users();
        user.setUserId(6);
        user.setEmail("teacher@example.com");
        user.setFirstName("Taylor");
        user.setLastName("Teacher");
        user.setRoles(Roles.TEACHER);
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));

        var result = service.getUserByEmail(user.getEmail());

        assertEquals(6, result.userId());
        assertEquals("teacher@example.com", result.email());
        assertEquals("Taylor", result.firstName());
        assertEquals("Teacher", result.lastName());
        assertEquals(Roles.TEACHER, result.role());
    }

    @Test
    void missingEmailReportsUserNotFound() {
        UsersRepository users = mock(UsersRepository.class);
        UserService service = new UserService(users);
        when(users.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertEquals("User not found", assertThrows(RuntimeException.class,
                () -> service.getUserByEmail("missing@example.com")).getMessage());
    }
}
