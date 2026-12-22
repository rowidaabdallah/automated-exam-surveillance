package com.invigi.dto;

import java.time.Instant;

public record ActivityLogResponse(Long id, Long userId, String userName, String activity, Instant timestamp) {
}
