package com.invigi.dto;

import com.invigi.model.ClassroomStatus;

import java.util.List;

public record ClassroomDetailsResponse(
        Long id,
        String name,
        String building,
        Integer capacity,
        ClassroomStatus status,
        Long activeSessionId,
        List<CameraResponse> cameras) {
}
