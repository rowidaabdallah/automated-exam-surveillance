package com.invigi.service;

import com.invigi.dto.CameraRequest;
import com.invigi.dto.CameraResponse;
import com.invigi.dto.PageResponse;
import com.invigi.exception.ApiException;
import com.invigi.model.Camera;
import com.invigi.model.CameraStatus;
import com.invigi.model.Classroom;
import com.invigi.model.User;
import com.invigi.repository.AlertRepository;
import com.invigi.repository.CameraRepository;
import com.invigi.repository.ClassroomRepository;
import com.invigi.repository.DetectionRepository;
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
class CameraServiceTest {

    @Mock
    private CameraRepository cameraRepository;
    @Mock
    private ClassroomRepository classroomRepository;
    @Mock
    private DetectionRepository detectionRepository;
    @Mock
    private AlertRepository alertRepository;
    @Mock
    private ActivityLogService activityLogService;

    private CameraService service;
    private User admin;
    private Classroom classroom;
    private Camera camera;

    @BeforeEach
    void setUp() {
        service = new CameraService(cameraRepository, classroomRepository, detectionRepository, alertRepository,
                activityLogService);

        admin = new User();
        admin.setId(1L);
        admin.setFullName("Yassen Samer");

        classroom = new Classroom();
        classroom.setId(1L);
        classroom.setName("Classroom A");

        camera = new Camera();
        camera.setId(5L);
        camera.setName("CAM-01");
        camera.setStreamUrl("rtsp://demo.local/a");
        camera.setStatus(CameraStatus.ONLINE);
        camera.setClassroom(classroom);
    }

    @Test
    @DisplayName("create: an unknown classroom returns 404")
    void createUnknownClassroom() {
        when(classroomRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new CameraRequest("CAM-09", "rtsp://x/y", null, 99L), admin))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("create: a camera without a status starts OFFLINE")
    void createDefaultsToOffline() {
        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));
        when(cameraRepository.save(any(Camera.class))).thenAnswer(invocation -> {
            Camera saved = invocation.getArgument(0);
            saved.setId(6L);
            return saved;
        });

        CameraResponse response = service.create(
                new CameraRequest(" CAM-09 ", " rtsp://demo.local/cam-9 ", null, 1L), admin);

        assertThat(response.id()).isEqualTo(6L);
        assertThat(response.name()).isEqualTo("CAM-09");
        assertThat(response.streamUrl()).isEqualTo("rtsp://demo.local/cam-9");
        assertThat(response.status()).isEqualTo(CameraStatus.OFFLINE);
        assertThat(response.classroomName()).isEqualTo("Classroom A");
        verify(activityLogService).log(eq(admin), contains("Added camera CAM-09"));
    }

    @Test
    @DisplayName("update: a camera can be moved to another classroom")
    void updateMovesCamera() {
        Classroom other = new Classroom();
        other.setId(2L);
        other.setName("Classroom B");
        when(cameraRepository.findById(5L)).thenReturn(Optional.of(camera));
        when(classroomRepository.findById(2L)).thenReturn(Optional.of(other));

        CameraResponse response = service.update(5L,
                new CameraRequest("CAM-01", "rtsp://demo.local/a", CameraStatus.OFFLINE, 2L), admin);

        assertThat(response.classroomId()).isEqualTo(2L);
        assertThat(response.classroomName()).isEqualTo("Classroom B");
        assertThat(response.status()).isEqualTo(CameraStatus.OFFLINE);
        verify(activityLogService).log(eq(admin), contains("Updated camera CAM-01"));
    }

    @Test
    @DisplayName("delete: a camera with detections cannot be deleted")
    void deleteCameraWithDetections() {
        when(cameraRepository.findById(5L)).thenReturn(Optional.of(camera));
        when(detectionRepository.existsByCameraId(5L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(5L, admin))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("history")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(cameraRepository, never()).delete(any(Camera.class));
    }

    @Test
    @DisplayName("delete: a camera with alerts cannot be deleted")
    void deleteCameraWithAlerts() {
        when(cameraRepository.findById(5L)).thenReturn(Optional.of(camera));
        when(detectionRepository.existsByCameraId(5L)).thenReturn(false);
        when(alertRepository.existsByCameraId(5L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(5L, admin))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("delete: a camera without history is deleted and logged")
    void deleteCamera() {
        when(cameraRepository.findById(5L)).thenReturn(Optional.of(camera));
        when(detectionRepository.existsByCameraId(5L)).thenReturn(false);
        when(alertRepository.existsByCameraId(5L)).thenReturn(false);

        service.delete(5L, admin);

        verify(cameraRepository).delete(camera);
        verify(activityLogService).log(eq(admin), contains("Deleted camera CAM-01"));
    }

    @Test
    @DisplayName("list: cameras are paged and mapped with their classroom")
    void listMapsCameras() {
        when(cameraRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(camera)));

        PageResponse<CameraResponse> page = service.list(null, 1L, 0, 10);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).classroomId()).isEqualTo(1L);
    }
}
