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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ExamSessionService {

    private final ExamSessionRepository examSessionRepository;
    private final ClassroomRepository classroomRepository;
    private final ActivityLogService activityLogService;

    public ExamSessionService(ExamSessionRepository examSessionRepository,
                              ClassroomRepository classroomRepository,
                              ActivityLogService activityLogService) {
        this.examSessionRepository = examSessionRepository;
        this.classroomRepository = classroomRepository;
        this.activityLogService = activityLogService;
    }

    public PageResponse<SessionResponse> list(SessionStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by("startTime").descending());

        Page<ExamSession> result = status == null
                ? examSessionRepository.findAll(pageable)
                : examSessionRepository.findByStatus(status, pageable);

        return PageResponse.from(result.map(ExamSessionService::toResponse));
    }

    public List<SessionResponse> active() {
        Page<ExamSession> result = examSessionRepository.findByStatus(SessionStatus.ACTIVE,
                PageRequest.of(0, 100, Sort.by("startTime").descending()));
        return result.getContent().stream().map(ExamSessionService::toResponse).toList();
    }

    public List<SessionResponse> previous() {
        Page<ExamSession> result = examSessionRepository.findByStatus(SessionStatus.COMPLETED,
                PageRequest.of(0, 100, Sort.by("startTime").descending()));
        return result.getContent().stream().map(ExamSessionService::toResponse).toList();
    }

    public SessionResponse get(Long id) {
        return toResponse(findSession(id));
    }

    @Transactional
    public SessionResponse start(StartSessionRequest request, User proctor) {
        Classroom classroom = classroomRepository.findById(request.classroomId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Classroom not found"));

        if (classroom.getStatus() == ClassroomStatus.UNAVAILABLE) {
            throw new ApiException(HttpStatus.CONFLICT, "Classroom is marked as unavailable");
        }
        if (classroom.getStatus() == ClassroomStatus.IN_SESSION
                || examSessionRepository.existsByClassroomIdAndStatus(classroom.getId(), SessionStatus.ACTIVE)) {
            throw new ApiException(HttpStatus.CONFLICT, "Classroom already has an active exam session");
        }

        ExamSession session = new ExamSession();
        session.setClassroom(classroom);
        session.setStartedBy(proctor);
        session.setStartTime(Instant.now());
        session.setStatus(SessionStatus.ACTIVE);
        examSessionRepository.save(session);

        classroom.setStatus(ClassroomStatus.IN_SESSION);
        classroomRepository.save(classroom);

        activityLogService.log(proctor,
                "Started exam session #" + session.getId() + " in classroom " + classroom.getName());
        return toResponse(session);
    }

    @Transactional
    public SessionResponse end(Long id, User proctor) {
        ExamSession session = findSession(id);

        if (session.getStatus() != SessionStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "Only an active session can be ended");
        }

        session.setEndTime(Instant.now());
        session.setStatus(SessionStatus.COMPLETED);
        examSessionRepository.save(session);

        Classroom classroom = session.getClassroom();
        if (classroom.getStatus() == ClassroomStatus.IN_SESSION) {
            classroom.setStatus(ClassroomStatus.AVAILABLE);
            classroomRepository.save(classroom);
        }

        activityLogService.log(proctor,
                "Ended exam session #" + session.getId() + " in classroom " + classroom.getName());
        return toResponse(session);
    }

    private ExamSession findSession(Long id) {
        return examSessionRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Exam session not found"));
    }

    static SessionResponse toResponse(ExamSession session) {
        long durationMinutes = 0;
        if (session.getStartTime() != null) {
            Instant end = session.getEndTime() != null ? session.getEndTime() : Instant.now();
            durationMinutes = Math.max(0, Duration.between(session.getStartTime(), end).toMinutes());
        }
        return new SessionResponse(
                session.getId(),
                session.getClassroom().getId(),
                session.getClassroom().getName(),
                session.getStartedBy().getId(),
                session.getStartedBy().getFullName(),
                session.getStartTime(),
                session.getEndTime(),
                session.getStatus(),
                durationMinutes);
    }
}
