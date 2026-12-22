package com.invigi.controller;

import com.invigi.dto.AlertResponse;
import com.invigi.dto.AlertStatusRequest;
import com.invigi.dto.ApiResponse;
import com.invigi.dto.PageResponse;
import com.invigi.model.AlertStatus;
import com.invigi.model.User;
import com.invigi.service.AlertService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AlertResponse>>> list(
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(required = false) Long sessionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.ok(alertService.list(status, sessionId, page, size)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AlertResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(alertService.get(id)));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<AlertResponse>> updateStatus(@PathVariable Long id,
                                                                   @Valid @RequestBody AlertStatusRequest request,
                                                                   @AuthenticationPrincipal User reviewer) {
        return ResponseEntity.ok(ApiResponse.ok("Alert status updated successfully",
                alertService.updateStatus(id, request.status(), reviewer)));
    }
}
