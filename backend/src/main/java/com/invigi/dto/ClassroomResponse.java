package com.invigi.dto;

import com.invigi.model.ClassroomStatus;

public record ClassroomResponse(
        Long id,
        String name,
        String building,
        Integer capacity,
        ClassroomStatus status,
        long cameraCount) {
}
