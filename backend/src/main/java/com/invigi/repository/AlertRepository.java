package com.invigi.repository;

import com.invigi.model.Alert;
import com.invigi.model.AlertStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AlertRepository extends JpaRepository<Alert, Long>, JpaSpecificationExecutor<Alert> {

    long countBySessionId(Long sessionId);

    long countBySessionIdAndStatus(Long sessionId, AlertStatus status);

    long countByStatus(AlertStatus status);

    boolean existsByCameraId(Long cameraId);

    List<Alert> findTop10ByOrderByCreatedAtDesc();

    Optional<Alert> findFirstBySessionIdAndCameraIdAndTrackingIdAndObjectTypeAndStatusAndCreatedAtAfterOrderByCreatedAtDesc(
            Long sessionId,
            Long cameraId,
            String trackingId,
            String objectType,
            AlertStatus status,
            Instant createdAt);
}
