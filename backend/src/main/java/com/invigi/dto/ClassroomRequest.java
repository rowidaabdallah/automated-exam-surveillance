package com.invigi.dto;

import com.invigi.model.ClassroomStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClassroomRequest(
        @NotBlank(message = "name is required")
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @Size(max = 120, message = "building must be at most 120 characters")
        String building,

        @Min(value = 1, message = "capacity must be at least 1")
        @Max(value = 1000, message = "capacity must be at most 1000")
        Integer capacity,

        ClassroomStatus status) {
}
