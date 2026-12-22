package com.invigi.repository;

import com.invigi.model.ExamSession;
import com.invigi.model.SessionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ExamSessionRepository extends JpaRepository<ExamSession, Long> {

    boolean existsByClassroomId(Long classroomId);

    boolean existsByClassroomIdAndStatus(Long classroomId, SessionStatus status);

    long countByStatus(SessionStatus status);

    Page<ExamSession> findByStatus(SessionStatus status, Pageable pageable);

    Optional<ExamSession> findFirstByClassroomIdAndStatusOrderByStartTimeDesc(Long classroomId, SessionStatus status);
}
