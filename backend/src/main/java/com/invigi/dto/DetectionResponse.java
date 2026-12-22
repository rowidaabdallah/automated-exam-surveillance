package com.invigi.dto;

public record DetectionResponse(
        Long detectionId,
        Long alertId,
        boolean alertCreated,
        boolean duplicateSuppressed,
        String message) {
}
