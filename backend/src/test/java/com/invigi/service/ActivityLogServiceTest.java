package com.invigi.service;

import com.invigi.dto.ActivityLogResponse;
import com.invigi.dto.PageResponse;
import com.invigi.model.ActivityLog;
import com.invigi.model.Role;
import com.invigi.model.User;
import com.invigi.repository.ActivityLogRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivityLogServiceTest {

    @Mock
    private ActivityLogRepository activityLogRepository;

    @Test
    @DisplayName("log: the entry keeps the user, the text and a timestamp")
    void logWritesEntry() {
        ActivityLogService service = new ActivityLogService(activityLogRepository);
        User admin = new User();
        admin.setId(1L);
        admin.setFullName("Yassen Samer");
        admin.setRole(Role.ADMIN);

        service.log(admin, "Created classroom Classroom A");

        ArgumentCaptor<ActivityLog> captor = ArgumentCaptor.forClass(ActivityLog.class);
        verify(activityLogRepository).save(captor.capture());
        assertThat(captor.getValue().getUser()).isSameAs(admin);
        assertThat(captor.getValue().getActivity()).isEqualTo("Created classroom Classroom A");
        assertThat(captor.getValue().getTimestamp()).isNotNull();
    }

    @Test
    @DisplayName("list: an entry without a user is attributed to System")
    void listFallsBackToSystem() {
        ActivityLogService service = new ActivityLogService(activityLogRepository);
        ActivityLog entry = new ActivityLog();
        entry.setId(1L);
        entry.setActivity("Detection ingested");
        entry.setTimestamp(Instant.parse("2026-12-22T09:00:00Z"));
        when(activityLogRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entry)));

        PageResponse<ActivityLogResponse> page = service.list(null, 0, 20);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).userName()).isEqualTo("System");
        assertThat(page.content().get(0).userId()).isNull();
    }
}
