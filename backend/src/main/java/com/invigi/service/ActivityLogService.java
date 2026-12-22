package com.invigi.service;

import com.invigi.dto.ActivityLogResponse;
import com.invigi.dto.PageResponse;
import com.invigi.model.ActivityLog;
import com.invigi.model.User;
import com.invigi.repository.ActivityLogRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@Transactional(readOnly = true)
public class ActivityLogService {

    private final ActivityLogRepository activityLogRepository;

    public ActivityLogService(ActivityLogRepository activityLogRepository) {
        this.activityLogRepository = activityLogRepository;
    }

    @Transactional
    public void log(User user, String activity) {
        ActivityLog entry = new ActivityLog();
        entry.setUser(user);
        entry.setActivity(activity);
        entry.setTimestamp(Instant.now());
        activityLogRepository.save(entry);
    }

    public PageResponse<ActivityLogResponse> list(String search, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by("timestamp").descending());

        Specification<ActivityLog> specification = (root, query, cb) -> {
            if (search == null || search.isBlank()) {
                return cb.conjunction();
            }
            String like = "%" + search.trim().toLowerCase() + "%";
            return cb.like(cb.lower(root.get("activity")), like);
        };

        return PageResponse.from(activityLogRepository.findAll(specification, pageable).map(ActivityLogService::toResponse));
    }

    static ActivityLogResponse toResponse(ActivityLog entry) {
        Long userId = entry.getUser() != null ? entry.getUser().getId() : null;
        String userName = entry.getUser() != null ? entry.getUser().getFullName() : "System";
        return new ActivityLogResponse(entry.getId(), userId, userName, entry.getActivity(), entry.getTimestamp());
    }
}
