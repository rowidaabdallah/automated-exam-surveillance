package com.invigi.controller;

import com.invigi.dto.ApiResponse;
import com.invigi.dto.SessionReportResponse;
import com.invigi.service.ReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/sessions/{sessionId}")
    public ResponseEntity<ApiResponse<SessionReportResponse>> sessionReport(@PathVariable Long sessionId) {
        return ResponseEntity.ok(ApiResponse.ok(reportService.sessionReport(sessionId)));
    }
}
