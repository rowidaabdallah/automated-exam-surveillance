package com.invigi.dto;

import com.invigi.model.AlertStatus;

import java.time.Instant;

public record AlertResponse(
        Long id,
        Long sessionId,
        String classroomName,
        Long cameraId,
        String cameraName,
        String trackingId,
        String objectType,
        Double confidence,
        Instant detectedAt,
        AlertStatus status,
        Long reviewedById,
        String reviewedByName,
        Instant reviewedAt,
        Instant createdAt,
        String frameBase64,
        Double boxX1,
        Double boxY1,
        Double boxX2,
        Double boxY2) {
}
