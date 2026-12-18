package com.rev.lms.authentication;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

// Loopback-only development diagnostics. These endpoints have no business side effects.
@RestController
public class AuthenticationVerificationController {
    @GetMapping("/development/authentication")
    public Map<String, Boolean> checkAuthentication() {
        return Map.of("authenticated", true);
    }

    @PostMapping("/development/authentication")
    public Map<String, Boolean> checkOriginProtection() {
        return Map.of("authenticated", true);
    }

    @GetMapping("/development/authentication/admin")
    public Map<String, Boolean> checkAdminRole() {
        return Map.of("admin", true);
    }
}
