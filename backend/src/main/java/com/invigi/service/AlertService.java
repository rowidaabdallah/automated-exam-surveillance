package com.invigi.service;

import com.invigi.dto.AlertResponse;
import com.invigi.dto.PageResponse;
import com.invigi.exception.ApiException;
import com.invigi.model.Alert;
import com.invigi.model.AlertStatus;
import com.invigi.model.User;
import com.invigi.repository.AlertRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class AlertService {

    private final AlertRepository alertRepository;
    private final ActivityLogService activityLogService;

    public AlertService(AlertRepository alertRepository, ActivityLogService activityLogService) {
        this.alertRepository = alertRepository;
        this.activityLogService = activityLogService;
    }

    public PageResponse<AlertResponse> list(AlertStatus status, Long sessionId, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by("createdAt").descending());

        Specification<Alert> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (sessionId != null) {
                predicates.add(cb.equal(root.get("session").get("id"), sessionId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return PageResponse.from(alertRepository.findAll(specification, pageable)
                .map(alert -> toResponse(alert, false)));
    }

    public AlertResponse get(Long id) {
        return toResponse(findAlert(id), true);
    }

    @Transactional
    public AlertResponse updateStatus(Long id, AlertStatus target, User reviewer) {
        Alert alert = findAlert(id);

        if (target == AlertStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "An alert cannot be moved back to PENDING");
        }
        if (alert.getStatus() == target) {
            throw new ApiException(HttpStatus.CONFLICT, "Alert already has status " + target.name());
        }
        if (alert.getStatus() == AlertStatus.CONFIRMED || alert.getStatus() == AlertStatus.FALSE_POSITIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "Alert is already closed");
        }

        alert.setStatus(target);
        alert.setReviewedBy(reviewer);
        alert.setReviewedAt(Instant.now());
        alertRepository.save(alert);

        activityLogService.log(reviewer, "Reviewed alert #" + alert.getId() + " as " + target.name());
        return toResponse(alert, true);
    }

    private Alert findAlert(Long id) {
        return alertRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Alert not found"));
    }

    static AlertResponse toResponse(Alert alert, boolean withFrame) {
        byte[] frame = withFrame ? alert.getFrameJpeg() : null;
        return new AlertResponse(
                alert.getId(),
                alert.getSession().getId(),
                alert.getSession().getClassroom().getName(),
                alert.getCamera().getId(),
                alert.getCamera().getName(),
                alert.getTrackingId(),
                alert.getObjectType(),
                alert.getConfidence(),
                alert.getDetectedAt(),
                alert.getStatus(),
                alert.getReviewedBy() != null ? alert.getReviewedBy().getId() : null,
                alert.getReviewedBy() != null ? alert.getReviewedBy().getFullName() : null,
                alert.getReviewedAt(),
                alert.getCreatedAt(),
                frame == null || frame.length == 0 ? null : Base64.getEncoder().encodeToString(frame),
                alert.getBoxX1(),
                alert.getBoxY1(),
                alert.getBoxX2(),
                alert.getBoxY2());
    }
}
