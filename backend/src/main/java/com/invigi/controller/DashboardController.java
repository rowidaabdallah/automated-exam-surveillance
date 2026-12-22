package com.invigi.controller;

import com.invigi.dto.AdminDashboardResponse;
import com.invigi.dto.ApiResponse;
import com.invigi.dto.ProctorDashboardResponse;
import com.invigi.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/admin")
    public ResponseEntity<ApiResponse<AdminDashboardResponse>> admin() {
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.adminDashboard()));
    }

    @GetMapping("/proctor")
    public ResponseEntity<ApiResponse<ProctorDashboardResponse>> proctor() {
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.proctorDashboard()));
    }
}
