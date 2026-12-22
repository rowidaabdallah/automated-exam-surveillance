package com.invigi.dto;

import com.invigi.model.CameraStatus;

public record CameraResponse(
        Long id,
        String name,
        String streamUrl,
        CameraStatus status,
        Long classroomId,
        String classroomName) {
}
