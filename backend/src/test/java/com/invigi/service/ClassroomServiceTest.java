package com.invigi.service;

import com.invigi.dto.ClassroomDetailsResponse;
import com.invigi.dto.ClassroomRequest;
import com.invigi.dto.ClassroomResponse;
import com.invigi.dto.PageResponse;
import com.invigi.exception.ApiException;
import com.invigi.model.Camera;
import com.invigi.model.CameraStatus;
import com.invigi.model.Classroom;
import com.invigi.model.ClassroomStatus;
import com.invigi.model.ExamSession;
import com.invigi.model.SessionStatus;
import com.invigi.model.User;
import com.invigi.repository.CameraRepository;
import com.invigi.repository.ClassroomRepository;
import com.invigi.repository.ExamSessionRepository;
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
class ClassroomServiceTest {

    @Mock
    private ClassroomRepository classroomRepository;
    @Mock
    private CameraRepository cameraRepository;
    @Mock
    private ExamSessionRepository examSessionRepository;
    @Mock
    private ActivityLogService activityLogService;

    private ClassroomService service;
    private User admin;
    private Classroom classroom;

    @BeforeEach
    void setUp() {
        service = new ClassroomService(classroomRepository, cameraRepository, examSessionRepository, activityLogService);

        admin = new User();
        admin.setId(1L);
        admin.setFullName("Yassen Samer");

        classroom = new Classroom();
        classroom.setId(1L);
        classroom.setName("Classroom A");
        classroom.setBuilding("Building A");
        classroom.setCapacity(40);
        classroom.setStatus(ClassroomStatus.AVAILABLE);
    }

    @Test
    @DisplayName("create: a duplicate name returns 409")
    void createDuplicateName() {
        when(classroomRepository.existsByNameIgnoreCase("Classroom A")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new ClassroomRequest("Classroom A", "B", 20, null), admin))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already exists")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("create: IN_SESSION cannot be requested by hand")
    void createWithInSessionStatus() {
        when(classroomRepository.existsByNameIgnoreCase("Classroom D")).thenReturn(false);

        assertThatThrownBy(() -> service.create(
                new ClassroomRequest("Classroom D", "B", 20, ClassroomStatus.IN_SESSION), admin))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("set automatically")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("create: a classroom without a status starts AVAILABLE")
    void createDefaultsToAvailable() {
        when(classroomRepository.existsByNameIgnoreCase("Classroom D")).thenReturn(false);
        when(classroomRepository.save(any(Classroom.class))).thenAnswer(invocation -> {
            Classroom saved = invocation.getArgument(0);
            saved.setId(4L);
            return saved;
        });
        when(cameraRepository.countByClassroomId(4L)).thenReturn(0L);

        ClassroomResponse response = service.create(new ClassroomRequest(" Classroom D ", "B", 20, null), admin);

        assertThat(response.id()).isEqualTo(4L);
        assertThat(response.name()).isEqualTo("Classroom D");
        assertThat(response.status()).isEqualTo(ClassroomStatus.AVAILABLE);
        assertThat(response.cameraCount()).isZero();
        verify(activityLogService).log(eq(admin), contains("Created classroom Classroom D"));
    }

    @Test
    @DisplayName("update: IN_SESSION cannot be requested by hand")
    void updateWithInSessionStatus() {
        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));

        assertThatThrownBy(() -> service.update(1L,
                new ClassroomRequest("Classroom A", "Building A", 40, ClassroomStatus.IN_SESSION), admin))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("update: a classroom in session cannot change status")
    void updateClassroomInSession() {
        classroom.setStatus(ClassroomStatus.IN_SESSION);
        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));

        assertThatThrownBy(() -> service.update(1L,
                new ClassroomRequest("Classroom A", "Building A", 40, ClassroomStatus.UNAVAILABLE), admin))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("active exam session")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("delete: a classroom in session cannot be deleted")
    void deleteClassroomInSession() {
        classroom.setStatus(ClassroomStatus.IN_SESSION);
        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));

        assertThatThrownBy(() -> service.delete(1L, admin))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(classroomRepository, never()).delete(any(Classroom.class));
    }

    @Test
    @DisplayName("delete: a classroom with cameras cannot be deleted")
    void deleteClassroomWithCameras() {
        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));
        when(cameraRepository.existsByClassroomId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L, admin))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("cameras assigned")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("delete: a classroom with session history cannot be deleted")
    void deleteClassroomWithHistory() {
        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));
        when(cameraRepository.existsByClassroomId(1L)).thenReturn(false);
        when(examSessionRepository.existsByClassroomId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L, admin))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("session history")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("delete: an empty classroom is deleted and the action is logged")
    void deleteEmptyClassroom() {
        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));
        when(cameraRepository.existsByClassroomId(1L)).thenReturn(false);
        when(examSessionRepository.existsByClassroomId(1L)).thenReturn(false);

        service.delete(1L, admin);

        verify(classroomRepository).delete(classroom);
        verify(activityLogService).log(eq(admin), contains("Deleted classroom Classroom A"));
    }

    @Test
    @DisplayName("get: the details carry the cameras and the active session id")
    void getIncludesCamerasAndSession() {
        Camera camera = new Camera();
        camera.setId(5L);
        camera.setName("CAM-01");
        camera.setStreamUrl("rtsp://demo.local/a");
        camera.setStatus(CameraStatus.ONLINE);
        camera.setClassroom(classroom);
        ExamSession active = new ExamSession();
        active.setId(10L);

        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));
        when(cameraRepository.findByClassroomIdOrderByNameAsc(1L)).thenReturn(List.of(camera));
        when(examSessionRepository.findFirstByClassroomIdAndStatusOrderByStartTimeDesc(1L, SessionStatus.ACTIVE))
                .thenReturn(Optional.of(active));

        ClassroomDetailsResponse details = service.get(1L);

        assertThat(details.cameras()).hasSize(1);
        assertThat(details.cameras().get(0).name()).isEqualTo("CAM-01");
        assertThat(details.activeSessionId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("list: classrooms are returned with their camera count")
    void listMapsClassrooms() {
        when(classroomRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(classroom)));
        when(cameraRepository.countByClassroomId(1L)).thenReturn(2L);

        PageResponse<ClassroomResponse> page = service.list(null, null, 0, 10);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).cameraCount()).isEqualTo(2L);
    }
}
