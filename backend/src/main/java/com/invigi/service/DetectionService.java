package com.invigi.service;

import com.invigi.dto.DetectionRequest;
import com.invigi.dto.DetectionResponse;
import com.invigi.exception.ApiException;
import com.invigi.model.Alert;
import com.invigi.model.AlertStatus;
import com.invigi.model.Camera;
import com.invigi.model.Detection;
import com.invigi.model.ExamSession;
import com.invigi.model.SessionStatus;
import com.invigi.repository.AlertRepository;
import com.invigi.repository.CameraRepository;
import com.invigi.repository.DetectionRepository;
import com.invigi.repository.ExamSessionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DetectionService {

    private static final int MAX_FRAME_BYTES = 4 * 1024 * 1024;

    private final ExamSessionRepository examSessionRepository;
    private final CameraRepository cameraRepository;
    private final DetectionRepository detectionRepository;
    private final AlertRepository alertRepository;
    private final double confidenceThreshold;
    private final long dedupeMinutes;
    private final Set<String> suspiciousObjects;

    public DetectionService(ExamSessionRepository examSessionRepository,
                            CameraRepository cameraRepository,
                            DetectionRepository detectionRepository,
                            AlertRepository alertRepository,
                            @Value("${invigi.ai.alert-confidence-threshold}") double confidenceThreshold,
                            @Value("${invigi.ai.dedupe-minutes}") long dedupeMinutes,
                            @Value("${invigi.ai.suspicious-objects}") String suspiciousObjects) {
        this.examSessionRepository = examSessionRepository;
        this.cameraRepository = cameraRepository;
        this.detectionRepository = detectionRepository;
        this.alertRepository = alertRepository;
        this.confidenceThreshold = confidenceThreshold;
        this.dedupeMinutes = dedupeMinutes;
        this.suspiciousObjects = Arrays.stream(suspiciousObjects.split(","))
                .map(String::trim)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toSet());
    }

    @Transactional
    public DetectionResponse ingest(DetectionRequest request) {
        ExamSession session = examSessionRepository.findById(request.sessionId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Exam session not found"));

        if (session.getStatus() != SessionStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "Detections are only accepted for active exam sessions");
        }

        Camera camera = cameraRepository.findById(request.cameraId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Camera not found"));

        if (camera.getClassroom() == null
                || !camera.getClassroom().getId().equals(session.getClassroom().getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Camera does not belong to the classroom of this exam session");
        }

        Instant detectedAt = resolveTimestamp(request.timestamp());
        String objectType = request.objectType().trim();
        String trackingId = request.trackingId().trim();

        Detection detection = new Detection();
        detection.setSession(session);
        detection.setCamera(camera);
        detection.setTrackingId(trackingId);
        detection.setObjectType(objectType);
        detection.setConfidence(request.confidence());
        detection.setDetectedAt(detectedAt);
        detection.setCreatedAt(Instant.now());
        detectionRepository.save(detection);

        if (!isSuspicious(objectType, request.confidence())) {
            return new DetectionResponse(detection.getId(), null, false, false,
                    "Detection stored, no alert required");
        }

        Instant windowStart = Instant.now().minusSeconds(dedupeMinutes * 60);
        Optional<Alert> existing = alertRepository
                .findFirstBySessionIdAndCameraIdAndTrackingIdAndObjectTypeAndStatusAndCreatedAtAfterOrderByCreatedAtDesc(
                        session.getId(), camera.getId(), trackingId, objectType, AlertStatus.PENDING, windowStart);

        if (existing.isPresent()) {
            return new DetectionResponse(detection.getId(), existing.get().getId(), false, true,
                    "Detection stored, duplicate alert suppressed");
        }

        Alert alert = new Alert();
        alert.setSession(session);
        alert.setCamera(camera);
        alert.setTrackingId(trackingId);
        alert.setObjectType(objectType);
        alert.setConfidence(request.confidence());
        alert.setDetectedAt(detectedAt);
        alert.setStatus(AlertStatus.PENDING);
        alert.setCreatedAt(Instant.now());
        alert.setFrameJpeg(decodeFrame(request.frame()));
        applyBox(alert, request.box());
        alertRepository.save(alert);

        return new DetectionResponse(detection.getId(), alert.getId(), true, false,
                "Detection stored and alert created");
    }

    private boolean isSuspicious(String objectType, Double confidence) {
        if (confidence == null || confidence < confidenceThreshold) {
            return false;
        }
        return suspiciousObjects.contains(objectType.toLowerCase(Locale.ROOT));
    }

    private byte[] decodeFrame(String frame) {
        if (frame == null || frame.isBlank()) {
            return null;
        }
        String payload = frame.trim();
        int comma = payload.indexOf(',');
        if (payload.startsWith("data:") && comma > 0) {
            payload = payload.substring(comma + 1);
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(payload.replaceAll("\\s", ""));
            if (bytes.length == 0 || bytes.length > MAX_FRAME_BYTES) {
                return null;
            }
            return bytes;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private void applyBox(Alert alert, List<Double> box) {
        if (box == null || box.size() != 4) {
            return;
        }
        Double x1 = clamp(box.get(0));
        Double y1 = clamp(box.get(1));
        Double x2 = clamp(box.get(2));
        Double y2 = clamp(box.get(3));
        if (x1 == null || y1 == null || x2 == null || y2 == null || x2 <= x1 || y2 <= y1) {
            return;
        }
        alert.setBoxX1(x1);
        alert.setBoxY1(y1);
        alert.setBoxX2(x2);
        alert.setBoxY2(y2);
    }

    private Double clamp(Double value) {
        if (value == null || value.isNaN() || value.isInfinite()) {
            return null;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }

    private Instant resolveTimestamp(LocalDateTime timestamp) {
        if (timestamp == null) {
            return Instant.now();
        }
        Instant detectedAt = timestamp.atZone(ZoneId.systemDefault()).toInstant();
        if (detectedAt.isAfter(Instant.now().plusSeconds(300))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Detection timestamp is in the future");
        }
        return detectedAt;
    }
}
