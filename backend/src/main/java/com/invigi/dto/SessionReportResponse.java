package com.invigi.dto;

import java.time.Instant;
import java.util.Map;

public record SessionReportResponse(
        Long sessionId,
        String classroomName,
        String building,
        Instant startTime,
        Instant endTime,
        long durationMinutes,
        long totalDetections,
        long totalAlerts,
        long confirmedAlerts,
        long falsePositiveAlerts,
        Map<String, Long> detectionTypes) {
}
