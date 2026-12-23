package com.invigi.service;

import com.invigi.dto.AlertResponse;
import com.invigi.dto.PageResponse;
import com.invigi.exception.ApiException;
import com.invigi.model.Alert;
import com.invigi.model.AlertStatus;
import com.invigi.model.Camera;
import com.invigi.model.Classroom;
import com.invigi.model.ExamSession;
import com.invigi.model.User;
import com.invigi.repository.AlertRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertServiceTest {

    @Mock
    private AlertRepository alertRepository;
    @Mock
    private ActivityLogService activityLogService;

    private AlertService service;
    private User reviewer;

    @BeforeEach
    void setUp() {
        service = new AlertService(alertRepository, activityLogService);
        reviewer = new User();
        reviewer.setId(7L);
        reviewer.setFullName("Sara Ahmed");
    }

    private Alert alert(long id, AlertStatus status) {
        Classroom classroom = new Classroom();
        classroom.setId(1L);
        classroom.setName("Classroom A");
        ExamSession session = new ExamSession();
        session.setId(10L);
        session.setClassroom(classroom);
        Camera camera = new Camera();
        camera.setId(5L);
        camera.setName("CAM-01");
        camera.setClassroom(classroom);

        Alert alert = new Alert();
        alert.setId(id);
        alert.setSession(session);
        alert.setCamera(camera);
        alert.setTrackingId("person-1");
        alert.setObjectType("cell phone");
        alert.setConfidence(0.92);
        alert.setDetectedAt(Instant.parse("2026-12-22T10:00:00Z"));
        alert.setStatus(status);
        return alert;
    }

    @Test
    @DisplayName("updateStatus: PENDING is not a valid target")
    void cannotMoveBackToPending() {
        when(alertRepository.findById(1L)).thenReturn(Optional.of(alert(1L, AlertStatus.REVIEWED)));

        assertThatThrownBy(() -> service.updateStatus(1L, AlertStatus.PENDING, reviewer))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("cannot be moved back to PENDING")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("updateStatus: setting the status an alert already has returns 409")
    void cannotRepeatStatus() {
        when(alertRepository.findById(1L)).thenReturn(Optional.of(alert(1L, AlertStatus.REVIEWED)));

        assertThatThrownBy(() -> service.updateStatus(1L, AlertStatus.REVIEWED, reviewer))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already has status")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("updateStatus: a closed alert cannot be changed")
    void closedAlertIsFinal() {
        when(alertRepository.findById(1L)).thenReturn(Optional.of(alert(1L, AlertStatus.CONFIRMED)));

        assertThatThrownBy(() -> service.updateStatus(1L, AlertStatus.FALSE_POSITIVE, reviewer))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already closed")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(alertRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateStatus: a pending alert becomes REVIEWED with the reviewer and a timestamp")
    void reviewSucceeds() {
        Alert pending = alert(1L, AlertStatus.PENDING);
        when(alertRepository.findById(1L)).thenReturn(Optional.of(pending));

        AlertResponse response = service.updateStatus(1L, AlertStatus.REVIEWED, reviewer);

        assertThat(response.status()).isEqualTo(AlertStatus.REVIEWED);
        assertThat(response.reviewedById()).isEqualTo(7L);
        assertThat(response.reviewedByName()).isEqualTo("Sara Ahmed");
        assertThat(response.reviewedAt()).isNotNull();
        verify(alertRepository).save(pending);
        verify(activityLogService).log(eq(reviewer), contains("Reviewed alert #1 as REVIEWED"));
    }

    @Test
    @DisplayName("get: an unknown alert returns 404")
    void getUnknownAlert() {
        when(alertRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(99L))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("get: the single-alert response carries the snapshot as base64")
    void getIncludesSnapshot() {
        Alert withFrame = alert(1L, AlertStatus.PENDING);
        withFrame.setFrameJpeg(new byte[]{10, 20, 30});
        when(alertRepository.findById(1L)).thenReturn(Optional.of(withFrame));

        AlertResponse response = service.get(1L);

        assertThat(response.frameBase64()).isEqualTo("ChQe");
        assertThat(response.classroomName()).isEqualTo("Classroom A");
        assertThat(response.cameraName()).isEqualTo("CAM-01");
    }

    @Test
    @DisplayName("list: alerts are listed without their snapshot to keep the payload small")
    void listOmitsSnapshot() {
        Alert withFrame = alert(1L, AlertStatus.PENDING);
        withFrame.setFrameJpeg(new byte[]{1, 2, 3});
        when(alertRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(withFrame)));

        PageResponse<AlertResponse> page = service.list(null, null, 0, 10);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).frameBase64()).isNull();
        assertThat(page.content().get(0).confidence()).isEqualTo(0.92);
    }
}
