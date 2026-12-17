package com.rev.lms_backend.controller;

import com.rev.lms_backend.dto.AdminDashboardResponse;
import com.rev.lms_backend.dto.request.CreateAdminRequest;
import com.rev.lms_backend.dto.response.UserResponse;
import com.rev.lms_backend.service.AdminService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/dashboard")
    public AdminDashboardResponse getDashboard(Principal principal) {
        return adminService.getDashboard(principal.getName());
    }

    @PostMapping("/admins")
    public ResponseEntity<UserResponse> createAdmin(
            Principal principal,
            @Valid @RequestBody CreateAdminRequest request) {
        UserResponse created = adminService.createAdmin(principal.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
