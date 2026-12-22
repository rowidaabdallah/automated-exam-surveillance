package com.invigi.dto;

import com.invigi.model.AlertStatus;
import jakarta.validation.constraints.NotNull;

public record AlertStatusRequest(@NotNull(message = "status is required") AlertStatus status) {
}
