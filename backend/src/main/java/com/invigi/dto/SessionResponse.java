package com.invigi.dto;

import com.invigi.model.SessionStatus;

import java.time.Instant;

public record SessionResponse(
        Long id,
        Long classroomId,
        String classroomName,
        Long startedById,
        String startedByName,
        Instant startTime,
        Instant endTime,
        SessionStatus status,
        long durationMinutes) {
}
