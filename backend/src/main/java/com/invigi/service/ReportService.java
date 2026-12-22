package com.invigi.service;

import com.invigi.dto.SessionReportResponse;
import com.invigi.exception.ApiException;
import com.invigi.model.AlertStatus;
import com.invigi.model.ExamSession;
import com.invigi.repository.AlertRepository;
import com.invigi.repository.DetectionRepository;
import com.invigi.repository.ExamSessionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private final ExamSessionRepository examSessionRepository;
    private final DetectionRepository detectionRepository;
    private final AlertRepository alertRepository;

    public ReportService(ExamSessionRepository examSessionRepository,
                         DetectionRepository detectionRepository,
                         AlertRepository alertRepository) {
        this.examSessionRepository = examSessionRepository;
        this.detectionRepository = detectionRepository;
        this.alertRepository = alertRepository;
    }

    public SessionReportResponse sessionReport(Long sessionId) {
        ExamSession session = examSessionRepository.findById(sessionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Exam session not found"));

        Instant end = session.getEndTime() != null ? session.getEndTime() : Instant.now();
        long durationMinutes = Math.max(0, Duration.between(session.getStartTime(), end).toMinutes());

        Map<String, Long> detectionTypes = new LinkedHashMap<>();
        List<Object[]> rows = detectionRepository.countByObjectType(sessionId);
        for (Object[] row : rows) {
            detectionTypes.put((String) row[0], ((Number) row[1]).longValue());
        }

        return new SessionReportResponse(
                session.getId(),
                session.getClassroom().getName(),
                session.getClassroom().getBuilding(),
                session.getStartTime(),
                session.getEndTime(),
                durationMinutes,
                detectionRepository.countBySessionId(sessionId),
                alertRepository.countBySessionId(sessionId),
                alertRepository.countBySessionIdAndStatus(sessionId, AlertStatus.CONFIRMED),
                alertRepository.countBySessionIdAndStatus(sessionId, AlertStatus.FALSE_POSITIVE),
                detectionTypes);
    }
}
