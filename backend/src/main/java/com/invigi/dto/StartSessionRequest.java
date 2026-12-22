package com.invigi.dto;

import jakarta.validation.constraints.NotNull;

public record StartSessionRequest(@NotNull(message = "classroomId is required") Long classroomId) {
}
