package com.invigi.dto;

import java.util.List;

public record AdminDashboardResponse(
        long totalUsers,
        long totalClassrooms,
        long totalCameras,
        long activeSessions,
        List<ActivityLogResponse> recentActivities) {
}
