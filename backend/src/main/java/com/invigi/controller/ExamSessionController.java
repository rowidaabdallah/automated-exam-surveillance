package com.invigi.controller;

import com.invigi.dto.ApiResponse;
import com.invigi.dto.PageResponse;
import com.invigi.dto.SessionResponse;
import com.invigi.dto.StartSessionRequest;
import com.invigi.model.SessionStatus;
import com.invigi.model.User;
import com.invigi.service.ExamSessionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sessions")
public class ExamSessionController {

    private final ExamSessionService examSessionService;

    public ExamSessionController(ExamSessionService examSessionService) {
        this.examSessionService = examSessionService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<SessionResponse>>> list(
            @RequestParam(required = false) SessionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.ok(examSessionService.list(status, page, size)));
    }

    @GetMapping("/active")
    public ResponseEntity<ApiResponse<List<SessionResponse>>> active() {
        return ResponseEntity.ok(ApiResponse.ok(examSessionService.active()));
    }

    @GetMapping("/previous")
    public ResponseEntity<ApiResponse<List<SessionResponse>>> previous() {
        return ResponseEntity.ok(ApiResponse.ok(examSessionService.previous()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SessionResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(examSessionService.get(id)));
    }

    @PostMapping("/start")
    public ResponseEntity<ApiResponse<SessionResponse>> start(@Valid @RequestBody StartSessionRequest request,
                                                              @AuthenticationPrincipal User proctor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Exam session started successfully",
                        examSessionService.start(request, proctor)));
    }

    @PatchMapping("/{id}/end")
    public ResponseEntity<ApiResponse<SessionResponse>> end(@PathVariable Long id,
                                                            @AuthenticationPrincipal User proctor) {
        return ResponseEntity.ok(ApiResponse.ok("Exam session ended successfully",
                examSessionService.end(id, proctor)));
    }
}
