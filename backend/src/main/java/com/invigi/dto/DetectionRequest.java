package com.invigi.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public record DetectionRequest(
        @NotNull(message = "sessionId is required")
        Long sessionId,

        @NotNull(message = "cameraId is required")
        Long cameraId,

        @NotBlank(message = "trackingId is required")
        @Size(max = 100, message = "trackingId must be at most 100 characters")
        String trackingId,

        @NotBlank(message = "objectType is required")
        @Size(max = 100, message = "objectType must be at most 100 characters")
        String objectType,

        @NotNull(message = "confidence is required")
        @DecimalMin(value = "0.0", message = "confidence must be between 0 and 1")
        @DecimalMax(value = "1.0", message = "confidence must be between 0 and 1")
        Double confidence,

        LocalDateTime timestamp,

        String frame,

        List<Double> box) {
}
