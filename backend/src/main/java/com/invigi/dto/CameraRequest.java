package com.invigi.dto;

import com.invigi.model.CameraStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CameraRequest(
        @NotBlank(message = "name is required")
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @NotBlank(message = "streamUrl is required")
        @Size(max = 500, message = "streamUrl must be at most 500 characters")
        String streamUrl,

        CameraStatus status,

        @NotNull(message = "classroomId is required")
        Long classroomId) {
}
