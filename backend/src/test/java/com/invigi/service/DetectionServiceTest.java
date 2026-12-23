package com.invigi.service;

import com.invigi.dto.DetectionRequest;
import com.invigi.dto.DetectionResponse;
import com.invigi.exception.ApiException;
import com.invigi.model.Alert;
import com.invigi.model.AlertStatus;
import com.invigi.model.Camera;
import com.invigi.model.Classroom;
import com.invigi.model.Detection;
import com.invigi.model.ExamSession;
import com.invigi.model.SessionStatus;
import com.invigi.repository.AlertRepository;
import com.invigi.repository.CameraRepository;
import com.invigi.repository.DetectionRepository;
import com.invigi.repository.ExamSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DetectionServiceTest {

    private static final double THRESHOLD = 0.60;
    private static final String SUSPICIOUS = "cell phone,book,cheating,giving code";

    @Mock
    private ExamSessionRepository examSessionRepository;
    @Mock
    private CameraRepository cameraRepository;
    @Mock
    private DetectionRepository detectionRepository;
    @Mock
    private AlertRepository alertRepository;

    private DetectionService service;
    private Classroom classroom;
    private ExamSession session;
    private Camera camera;

    @BeforeEach
    void setUp() {
        service = new DetectionService(examSessionRepository, cameraRepository, detectionRepository,
                alertRepository, THRESHOLD, 2L, SUSPICIOUS);

        classroom = new Classroom();
        classroom.setId(1L);
        classroom.setName("Classroom A");

        session = new ExamSession();
        session.setId(10L);
        session.setClassroom(classroom);
        session.setStatus(SessionStatus.ACTIVE);

        camera = new Camera();
        camera.setId(5L);
        camera.setName("CAM-01");
        camera.setClassroom(classroom);
    }

    private DetectionRequest request(String objectType, double confidence) {
        return new DetectionRequest(10L, 5L, "person-1", objectType, confidence, null, null, null);
    }

    private void givenActiveSessionAndCamera() {
        when(examSessionRepository.findById(10L)).thenReturn(Optional.of(session));
        when(cameraRepository.findById(5L)).thenReturn(Optional.of(camera));
        when(detectionRepository.save(any(Detection.class))).thenAnswer(invocation -> {
            Detection saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });
    }

    @Test
    @DisplayName("ingest: unknown session id returns 404")
    void ingestUnknownSession() {
        when(examSessionRepository.findById(99L)).thenReturn(Optional.empty());
        DetectionRequest request = new DetectionRequest(99L, 5L, "t1", "cell phone", 0.9, null, null, null);

        assertThatThrownBy(() -> service.ingest(request))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("ingest: session that is not ACTIVE returns 409")
    void ingestInactiveSession() {
        session.setStatus(SessionStatus.COMPLETED);
        when(examSessionRepository.findById(10L)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.ingest(request("cell phone", 0.9)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("active exam sessions")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(detectionRepository, never()).save(any());
    }

    @Test
    @DisplayName("ingest: unknown camera returns 404")
    void ingestUnknownCamera() {
        when(examSessionRepository.findById(10L)).thenReturn(Optional.of(session));
        when(cameraRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.ingest(request("cell phone", 0.9)))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("ingest: camera of another classroom returns 400")
    void ingestCameraFromOtherClassroom() {
        Classroom other = new Classroom();
        other.setId(2L);
        camera.setClassroom(other);
        when(examSessionRepository.findById(10L)).thenReturn(Optional.of(session));
        when(cameraRepository.findById(5L)).thenReturn(Optional.of(camera));

        assertThatThrownBy(() -> service.ingest(request("cell phone", 0.9)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("does not belong")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("ingest: confidence below the threshold stores the detection but creates no alert")
    void ingestBelowThreshold() {
        givenActiveSessionAndCamera();

        DetectionResponse response = service.ingest(request("cell phone", 0.42));

        assertThat(response.detectionId()).isEqualTo(100L);
        assertThat(response.alertCreated()).isFalse();
        assertThat(response.duplicateSuppressed()).isFalse();
        assertThat(response.message()).contains("no alert required");
        verify(alertRepository, never()).save(any());
    }

    @Test
    @DisplayName("ingest: object type outside the suspicious list creates no alert")
    void ingestHarmlessObjectType() {
        givenActiveSessionAndCamera();

        DetectionResponse response = service.ingest(request("chair", 0.99));

        assertThat(response.alertCreated()).isFalse();
        verify(alertRepository, never()).save(any());
    }

    @Test
    @DisplayName("ingest: suspicious type is matched case-insensitively")
    void ingestSuspiciousTypeIsCaseInsensitive() {
        givenActiveSessionAndCamera();
        when(alertRepository.findFirstBySessionIdAndCameraIdAndTrackingIdAndObjectTypeAndStatusAndCreatedAtAfterOrderByCreatedAtDesc(
                anyLong(), anyLong(), anyString(), anyString(), eq(AlertStatus.PENDING), any(Instant.class)))
                .thenReturn(Optional.empty());
        when(alertRepository.save(any(Alert.class))).thenAnswer(invocation -> {
            Alert saved = invocation.getArgument(0);
            saved.setId(500L);
            return saved;
        });

        DetectionResponse response = service.ingest(request("CELL PHONE", 0.88));

        assertThat(response.alertCreated()).isTrue();
        assertThat(response.alertId()).isEqualTo(500L);
    }

    @Test
    @DisplayName("ingest: a qualifying detection creates a PENDING alert with the frame and a normalised box")
    void ingestCreatesAlert() {
        givenActiveSessionAndCamera();
        when(alertRepository.findFirstBySessionIdAndCameraIdAndTrackingIdAndObjectTypeAndStatusAndCreatedAtAfterOrderByCreatedAtDesc(
                anyLong(), anyLong(), anyString(), anyString(), eq(AlertStatus.PENDING), any(Instant.class)))
                .thenReturn(Optional.empty());
        when(alertRepository.save(any(Alert.class))).thenAnswer(invocation -> {
            Alert saved = invocation.getArgument(0);
            saved.setId(500L);
            return saved;
        });

        String frame = "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(new byte[]{1, 2, 3, 4});
        DetectionRequest request = new DetectionRequest(10L, 5L, "person-7", "cell phone", 0.91, null, frame,
                List.of(-0.2, 0.1, 1.5, 0.9));

        DetectionResponse response = service.ingest(request);

        assertThat(response.alertCreated()).isTrue();
        assertThat(response.duplicateSuppressed()).isFalse();

        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        Alert saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(AlertStatus.PENDING);
        assertThat(saved.getObjectType()).isEqualTo("cell phone");
        assertThat(saved.getTrackingId()).isEqualTo("person-7");
        assertThat(saved.getFrameJpeg()).containsExactly(1, 2, 3, 4);
        assertThat(saved.getBoxX1()).isEqualTo(0.0);
        assertThat(saved.getBoxY1()).isEqualTo(0.1);
        assertThat(saved.getBoxX2()).isEqualTo(1.0);
        assertThat(saved.getBoxY2()).isEqualTo(0.9);
    }

    @Test
    @DisplayName("ingest: an existing PENDING alert inside the dedupe window suppresses the new alert")
    void ingestSuppressesDuplicate() {
        givenActiveSessionAndCamera();
        Alert existing = new Alert();
        existing.setId(77L);
        when(alertRepository.findFirstBySessionIdAndCameraIdAndTrackingIdAndObjectTypeAndStatusAndCreatedAtAfterOrderByCreatedAtDesc(
                anyLong(), anyLong(), anyString(), anyString(), eq(AlertStatus.PENDING), any(Instant.class)))
                .thenReturn(Optional.of(existing));

        DetectionResponse response = service.ingest(request("cell phone", 0.95));

        assertThat(response.alertCreated()).isFalse();
        assertThat(response.duplicateSuppressed()).isTrue();
        assertThat(response.alertId()).isEqualTo(77L);
        verify(alertRepository, never()).save(any());
    }

    @Test
    @DisplayName("ingest: a broken base64 frame is dropped instead of failing the request")
    void ingestBrokenFrameIsIgnored() {
        givenActiveSessionAndCamera();
        when(alertRepository.findFirstBySessionIdAndCameraIdAndTrackingIdAndObjectTypeAndStatusAndCreatedAtAfterOrderByCreatedAtDesc(
                anyLong(), anyLong(), anyString(), anyString(), eq(AlertStatus.PENDING), any(Instant.class)))
                .thenReturn(Optional.empty());
        when(alertRepository.save(any(Alert.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DetectionRequest request = new DetectionRequest(10L, 5L, "person-1", "cell phone", 0.9, null,
                "data:image/jpeg;base64,%%%not-base64%%%", null);

        service.ingest(request);

        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        assertThat(captor.getValue().getFrameJpeg()).isNull();
    }

    @Test
    @DisplayName("ingest: a detection timestamp far in the future is rejected with 400")
    void ingestFutureTimestamp() {
        when(examSessionRepository.findById(10L)).thenReturn(Optional.of(session));
        when(cameraRepository.findById(5L)).thenReturn(Optional.of(camera));
        DetectionRequest request = new DetectionRequest(10L, 5L, "person-1", "cell phone", 0.9,
                LocalDateTime.now().plusHours(2), null, null);

        assertThatThrownBy(() -> service.ingest(request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("future")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("ingest: an inverted box is ignored and the alert keeps null coordinates")
    void ingestInvalidBox() {
        givenActiveSessionAndCamera();
        when(alertRepository.findFirstBySessionIdAndCameraIdAndTrackingIdAndObjectTypeAndStatusAndCreatedAtAfterOrderByCreatedAtDesc(
                anyLong(), anyLong(), anyString(), anyString(), eq(AlertStatus.PENDING), any(Instant.class)))
                .thenReturn(Optional.empty());
        when(alertRepository.save(any(Alert.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DetectionRequest request = new DetectionRequest(10L, 5L, "person-1", "cell phone", 0.9, null, null,
                List.of(0.8, 0.8, 0.2, 0.2));

        service.ingest(request);

        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        assertThat(captor.getValue().getBoxX1()).isNull();
        assertThat(captor.getValue().getBoxY1()).isNull();
    }

    @Test
    @DisplayName("ingest: the stored detection keeps the trimmed tracking id and object type")
    void ingestStoresDetectionFields() {
        givenActiveSessionAndCamera();
        when(alertRepository.findFirstBySessionIdAndCameraIdAndTrackingIdAndObjectTypeAndStatusAndCreatedAtAfterOrderByCreatedAtDesc(
                anyLong(), anyLong(), anyString(), anyString(), eq(AlertStatus.PENDING), any(Instant.class)))
                .thenReturn(Optional.empty());
        when(alertRepository.save(any(Alert.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DetectionRequest request = new DetectionRequest(10L, 5L, "  person-3  ", "  cell phone  ", 0.7, null, null, null);
        service.ingest(request);

        ArgumentCaptor<Detection> captor = ArgumentCaptor.forClass(Detection.class);
        verify(detectionRepository).save(captor.capture());
        Detection saved = captor.getValue();
        assertThat(saved.getTrackingId()).isEqualTo("person-3");
        assertThat(saved.getObjectType()).isEqualTo("cell phone");
        assertThat(saved.getSession()).isSameAs(session);
        assertThat(saved.getCamera()).isSameAs(camera);
        assertThat(saved.getDetectedAt()).isNotNull();
    }
}
