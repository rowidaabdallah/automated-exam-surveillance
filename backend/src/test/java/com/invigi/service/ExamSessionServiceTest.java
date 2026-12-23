package com.invigi.service;

import com.invigi.dto.PageResponse;
import com.invigi.dto.SessionResponse;
import com.invigi.dto.StartSessionRequest;
import com.invigi.exception.ApiException;
import com.invigi.model.Classroom;
import com.invigi.model.ClassroomStatus;
import com.invigi.model.ExamSession;
import com.invigi.model.SessionStatus;
import com.invigi.model.User;
import com.invigi.repository.ClassroomRepository;
import com.invigi.repository.ExamSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
class ExamSessionServiceTest {

    @Mock
    private ExamSessionRepository examSessionRepository;
    @Mock
    private ClassroomRepository classroomRepository;
    @Mock
    private ActivityLogService activityLogService;

    private ExamSessionService service;
    private Classroom classroom;
    private User proctor;

    @BeforeEach
    void setUp() {
        service = new ExamSessionService(examSessionRepository, classroomRepository, activityLogService);

        classroom = new Classroom();
        classroom.setId(1L);
        classroom.setName("Classroom A");
        classroom.setStatus(ClassroomStatus.AVAILABLE);

        proctor = new User();
        proctor.setId(7L);
        proctor.setFullName("Sara Ahmed");
        proctor.setEmail("proctor@invigi.com");
    }

    private ExamSession session(long id, SessionStatus status, Classroom room) {
        ExamSession session = new ExamSession();
        session.setId(id);
        session.setClassroom(room);
        session.setStartedBy(proctor);
        session.setStartTime(Instant.now().minus(10, ChronoUnit.MINUTES));
        session.setStatus(status);
        return session;
    }

    @Test
    @DisplayName("start: unknown classroom returns 404")
    void startUnknownClassroom() {
        when(classroomRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.start(new StartSessionRequest(9L), proctor))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("start: an unavailable classroom returns 409")
    void startUnavailableClassroom() {
        classroom.setStatus(ClassroomStatus.UNAVAILABLE);
        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));

        assertThatThrownBy(() -> service.start(new StartSessionRequest(1L), proctor))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("unavailable")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(examSessionRepository, never()).save(any());
    }

    @Test
    @DisplayName("start: a classroom that is already in session returns 409")
    void startClassroomAlreadyInSession() {
        classroom.setStatus(ClassroomStatus.IN_SESSION);
        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));

        assertThatThrownBy(() -> service.start(new StartSessionRequest(1L), proctor))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already has an active exam session")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("start: a second active session in the same classroom returns 409")
    void startWhenActiveSessionExists() {
        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));
        when(examSessionRepository.existsByClassroomIdAndStatus(1L, SessionStatus.ACTIVE)).thenReturn(true);

        assertThatThrownBy(() -> service.start(new StartSessionRequest(1L), proctor))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("start: a successful start creates an ACTIVE session, marks the classroom IN_SESSION and logs it")
    void startSucceeds() {
        when(classroomRepository.findById(1L)).thenReturn(Optional.of(classroom));
        when(examSessionRepository.existsByClassroomIdAndStatus(1L, SessionStatus.ACTIVE)).thenReturn(false);
        when(examSessionRepository.save(any(ExamSession.class))).thenAnswer(invocation -> {
            ExamSession saved = invocation.getArgument(0);
            saved.setId(50L);
            return saved;
        });

        SessionResponse response = service.start(new StartSessionRequest(1L), proctor);

        assertThat(response.id()).isEqualTo(50L);
        assertThat(response.status()).isEqualTo(SessionStatus.ACTIVE);
        assertThat(response.classroomName()).isEqualTo("Classroom A");
        assertThat(response.startedByName()).isEqualTo("Sara Ahmed");
        assertThat(response.durationMinutes()).isZero();
        assertThat(classroom.getStatus()).isEqualTo(ClassroomStatus.IN_SESSION);
        verify(classroomRepository).save(classroom);
        verify(activityLogService).log(eq(proctor), contains("Started exam session #50"));
    }

    @Test
    @DisplayName("end: a session that is not ACTIVE returns 409")
    void endNonActiveSession() {
        when(examSessionRepository.findById(50L)).thenReturn(Optional.of(session(50L, SessionStatus.COMPLETED, classroom)));

        assertThatThrownBy(() -> service.end(50L, proctor))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Only an active session can be ended")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("end: a successful end completes the session and releases the classroom")
    void endSucceeds() {
        classroom.setStatus(ClassroomStatus.IN_SESSION);
        ExamSession active = session(50L, SessionStatus.ACTIVE, classroom);
        active.setStartTime(Instant.now().minus(90, ChronoUnit.MINUTES));
        when(examSessionRepository.findById(50L)).thenReturn(Optional.of(active));

        SessionResponse response = service.end(50L, proctor);

        assertThat(response.status()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(response.endTime()).isNotNull();
        assertThat(response.durationMinutes()).isBetween(89L, 91L);
        assertThat(classroom.getStatus()).isEqualTo(ClassroomStatus.AVAILABLE);
        verify(classroomRepository).save(classroom);
        verify(activityLogService).log(eq(proctor), contains("Ended exam session #50"));
    }

    @Test
    @DisplayName("end: a classroom that is not IN_SESSION is left untouched")
    void endLeavesForeignClassroomAlone() {
        classroom.setStatus(ClassroomStatus.AVAILABLE);
        when(examSessionRepository.findById(50L)).thenReturn(Optional.of(session(50L, SessionStatus.ACTIVE, classroom)));

        service.end(50L, proctor);

        verify(classroomRepository, never()).save(any());
    }

    @Test
    @DisplayName("get: an unknown session returns 404")
    void getUnknownSession() {
        when(examSessionRepository.findById(3L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(3L))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("list: a page of sessions is mapped with its duration")
    void listMapsPage() {
        ExamSession done = session(1L, SessionStatus.COMPLETED, classroom);
        done.setStartTime(Instant.parse("2026-12-20T08:00:00Z"));
        done.setEndTime(Instant.parse("2026-12-20T09:30:00Z"));
        when(examSessionRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(done)));

        PageResponse<SessionResponse> page = service.list(null, 0, 10);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).durationMinutes()).isEqualTo(90L);
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("list: the page size is clamped between 1 and 100")
    void listClampsPageSize() {
        when(examSessionRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list(null, -3, 5000);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(examSessionRepository).findAll(captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(100);
    }
}
