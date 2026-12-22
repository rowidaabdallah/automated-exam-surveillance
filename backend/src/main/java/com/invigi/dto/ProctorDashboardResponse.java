package com.invigi.dto;

import java.util.List;

public record ProctorDashboardResponse(
        long availableClassrooms,
        long activeSessions,
        long onlineCameras,
        long pendingAlerts,
        List<AlertResponse> recentAlerts) {
}
