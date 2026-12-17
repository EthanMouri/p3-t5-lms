package com.rev.lms_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;

import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.security.JwtAuthenticationFilter;
import com.rev.lms_backend.security.JwtService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

class JwtSecurityTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    private final JwtService jwtService = new JwtService();
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService);
    private final Users user = user("student@example.com");

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jwtService, "secret", SECRET);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void generatedTokenContainsUserClaimsAndValidatesOnlyForItsOwner() {
        String token = jwtService.generateToken(user);

        assertEquals(user.getEmail(), jwtService.extractEmail(token));
        assertTrue(jwtService.isTokenValid(token, user));
        assertFalse(jwtService.isTokenValid(token, user("another@example.com")));
        assertEquals(42, jwtService.extractAllClaims(token).get("userId", Integer.class));
        assertEquals(Roles.STUDENT.name(), jwtService.extractAllClaims(token).get("role", String.class));
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        JwtService otherService = new JwtService();
        byte[] otherKey = new byte[32];
        otherKey[0] = 1;
        ReflectionTestUtils.setField(otherService, "secret",
                Base64.getEncoder().encodeToString(otherKey));

        assertThrows(JwtException.class,
                () -> jwtService.extractAllClaims(otherService.generateToken(user)));
    }

    @Test
    void filterAuthenticatesFromAccessTokenCookieAndContinuesChain() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(new MockServletContext());
        request.setCookies(new Cookie("access_token", jwtService.generateToken(user)));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals(user.getEmail(),
                SecurityContextHolder.getContext().getAuthentication().getName());
        assertTrue(SecurityContextHolder.getContext().getAuthentication()
                .getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_STUDENT")));
    }

    @Test
    void filterClearsAuthenticationForInvalidTokenAndContinuesChain() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "stale@example.com", null, java.util.List.of()));
        MockHttpServletRequest request = new MockHttpServletRequest(new MockServletContext());
        request.setCookies(new Cookie("access_token", "not-a-jwt"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void filterLeavesAnonymousRequestsUnauthenticated() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(new MockServletContext());
        request.setCookies(new Cookie("theme", "dark"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void filterContinuesWhenTheRequestHasNoCookies() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(new MockServletContext());
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request,response,chain);

        assertNotNull(chain.getRequest());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    private static Users user(String email) {
        Users user = new Users();
        user.setUserId(42);
        user.setEmail(email);
        user.setRoles(Roles.STUDENT);
        return user;
    }
}
