package com.invigi.service;

import com.invigi.dto.CameraResponse;
import com.invigi.dto.ClassroomDetailsResponse;
import com.invigi.dto.ClassroomRequest;
import com.invigi.dto.ClassroomResponse;
import com.invigi.dto.PageResponse;
import com.invigi.exception.ApiException;
import com.invigi.model.Classroom;
import com.invigi.model.ClassroomStatus;
import com.invigi.model.ExamSession;
import com.invigi.model.SessionStatus;
import com.invigi.model.User;
import com.invigi.repository.CameraRepository;
import com.invigi.repository.ClassroomRepository;
import com.invigi.repository.ExamSessionRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ClassroomService {

    private final ClassroomRepository classroomRepository;
    private final CameraRepository cameraRepository;
    private final ExamSessionRepository examSessionRepository;
    private final ActivityLogService activityLogService;

    public ClassroomService(ClassroomRepository classroomRepository,
                            CameraRepository cameraRepository,
                            ExamSessionRepository examSessionRepository,
                            ActivityLogService activityLogService) {
        this.classroomRepository = classroomRepository;
        this.cameraRepository = cameraRepository;
        this.examSessionRepository = examSessionRepository;
        this.activityLogService = activityLogService;
    }

    public PageResponse<ClassroomResponse> list(String search, ClassroomStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by("name").ascending());

        Specification<Classroom> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String like = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), like),
                        cb.like(cb.lower(root.get("building")), like)));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return PageResponse.from(classroomRepository.findAll(specification, pageable).map(this::toResponse));
    }

    public ClassroomDetailsResponse get(Long id) {
        Classroom classroom = findClassroom(id);
        List<CameraResponse> cameras = cameraRepository.findByClassroomIdOrderByNameAsc(id).stream()
                .map(CameraService::toResponse)
                .toList();
        Long activeSessionId = examSessionRepository
                .findFirstByClassroomIdAndStatusOrderByStartTimeDesc(id, SessionStatus.ACTIVE)
                .map(ExamSession::getId)
                .orElse(null);

        return new ClassroomDetailsResponse(
                classroom.getId(),
                classroom.getName(),
                classroom.getBuilding(),
                classroom.getCapacity(),
                classroom.getStatus(),
                activeSessionId,
                cameras);
    }

    @Transactional
    public ClassroomResponse create(ClassroomRequest request, User actor) {
        if (classroomRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "A classroom with this name already exists");
        }
        ClassroomStatus status = request.status() == null ? ClassroomStatus.AVAILABLE : request.status();
        if (status == ClassroomStatus.IN_SESSION) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IN_SESSION is set automatically when an exam session starts");
        }

        Classroom classroom = new Classroom();
        classroom.setName(request.name().trim());
        classroom.setBuilding(request.building());
        classroom.setCapacity(request.capacity());
        classroom.setStatus(status);
        classroomRepository.save(classroom);

        activityLogService.log(actor, "Created classroom " + classroom.getName());
        return toResponse(classroom);
    }

    @Transactional
    public ClassroomResponse update(Long id, ClassroomRequest request, User actor) {
        Classroom classroom = findClassroom(id);

        if (request.status() == ClassroomStatus.IN_SESSION) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IN_SESSION is set automatically when an exam session starts");
        }
        if (classroom.getStatus() == ClassroomStatus.IN_SESSION && request.status() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "Classroom has an active exam session and cannot change status");
        }

        classroom.setName(request.name().trim());
        classroom.setBuilding(request.building());
        classroom.setCapacity(request.capacity());
        if (request.status() != null) {
            classroom.setStatus(request.status());
        }
        classroomRepository.save(classroom);

        activityLogService.log(actor, "Updated classroom " + classroom.getName());
        return toResponse(classroom);
    }

    @Transactional
    public void delete(Long id, User actor) {
        Classroom classroom = findClassroom(id);

        if (classroom.getStatus() == ClassroomStatus.IN_SESSION) {
            throw new ApiException(HttpStatus.CONFLICT, "Classroom has an active exam session");
        }
        if (cameraRepository.existsByClassroomId(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "Classroom still has cameras assigned");
        }
        if (examSessionRepository.existsByClassroomId(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "Classroom has exam session history and cannot be deleted");
        }

        classroomRepository.delete(classroom);
        activityLogService.log(actor, "Deleted classroom " + classroom.getName());
    }

    private Classroom findClassroom(Long id) {
        return classroomRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Classroom not found"));
    }

    private ClassroomResponse toResponse(Classroom classroom) {
        long cameraCount = cameraRepository.countByClassroomId(classroom.getId());
        return new ClassroomResponse(
                classroom.getId(),
                classroom.getName(),
                classroom.getBuilding(),
                classroom.getCapacity(),
                classroom.getStatus(),
                cameraCount);
    }
}
