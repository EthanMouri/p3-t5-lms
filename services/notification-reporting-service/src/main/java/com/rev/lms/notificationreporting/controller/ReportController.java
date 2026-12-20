package com.rev.lms.notificationreporting.controller;

import com.rev.lms.notificationreporting.dto.ReportSummaryResponse;
import com.rev.lms.notificationreporting.service.ReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReportController {
    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping({"/api/v1/admin/reports/summary", "/api/admin/dashboard"})
    public ReportSummaryResponse summary(@org.springframework.security.core.annotation.AuthenticationPrincipal org.springframework.security.oauth2.jwt.Jwt jwt) {
        return reportService.summary(jwt.getTokenValue());
    }
}
