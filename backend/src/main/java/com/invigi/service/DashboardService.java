package com.invigi.service;

import com.invigi.dto.ActivityLogResponse;
import com.invigi.dto.AdminDashboardResponse;
import com.invigi.dto.AlertResponse;
import com.invigi.dto.ProctorDashboardResponse;
import com.invigi.model.AlertStatus;
import com.invigi.model.CameraStatus;
import com.invigi.model.ClassroomStatus;
import com.invigi.model.SessionStatus;
import com.invigi.repository.ActivityLogRepository;
import com.invigi.repository.AlertRepository;
import com.invigi.repository.CameraRepository;
import com.invigi.repository.ClassroomRepository;
import com.invigi.repository.ExamSessionRepository;
import com.invigi.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final UserRepository userRepository;
    private final ClassroomRepository classroomRepository;
    private final CameraRepository cameraRepository;
    private final ExamSessionRepository examSessionRepository;
    private final AlertRepository alertRepository;
    private final ActivityLogRepository activityLogRepository;

    public DashboardService(UserRepository userRepository,
                            ClassroomRepository classroomRepository,
                            CameraRepository cameraRepository,
                            ExamSessionRepository examSessionRepository,
                            AlertRepository alertRepository,
                            ActivityLogRepository activityLogRepository) {
        this.userRepository = userRepository;
        this.classroomRepository = classroomRepository;
        this.cameraRepository = cameraRepository;
        this.examSessionRepository = examSessionRepository;
        this.alertRepository = alertRepository;
        this.activityLogRepository = activityLogRepository;
    }

    public AdminDashboardResponse adminDashboard() {
        List<ActivityLogResponse> recentActivities = activityLogRepository.findTop10ByOrderByTimestampDesc().stream()
                .map(ActivityLogService::toResponse)
                .toList();

        return new AdminDashboardResponse(
                userRepository.count(),
                classroomRepository.count(),
                cameraRepository.count(),
                examSessionRepository.countByStatus(SessionStatus.ACTIVE),
                recentActivities);
    }

    public ProctorDashboardResponse proctorDashboard() {
        List<AlertResponse> recentAlerts = alertRepository.findTop10ByOrderByCreatedAtDesc().stream()
                .map(alert -> AlertService.toResponse(alert, false))
                .toList();

        return new ProctorDashboardResponse(
                classroomRepository.countByStatus(ClassroomStatus.AVAILABLE),
                examSessionRepository.countByStatus(SessionStatus.ACTIVE),
                cameraRepository.countByStatus(CameraStatus.ONLINE),
                alertRepository.countByStatus(AlertStatus.PENDING),
                recentAlerts);
    }
}
