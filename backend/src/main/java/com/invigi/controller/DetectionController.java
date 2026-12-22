package com.invigi.controller;

import com.invigi.dto.ApiResponse;
import com.invigi.dto.DetectionRequest;
import com.invigi.dto.DetectionResponse;
import com.invigi.service.DetectionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class DetectionController {

    private final DetectionService detectionService;

    public DetectionController(DetectionService detectionService) {
        this.detectionService = detectionService;
    }

    @PostMapping("/detections")
    public ResponseEntity<ApiResponse<DetectionResponse>> ingest(@Valid @RequestBody DetectionRequest request) {
        DetectionResponse response = detectionService.ingest(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response.message(), response));
    }
}
