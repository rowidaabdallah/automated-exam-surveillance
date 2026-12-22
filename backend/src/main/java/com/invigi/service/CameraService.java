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
public class CameraService {

    private final CameraRepository cameraRepository;
    private final ClassroomRepository classroomRepository;
    private final DetectionRepository detectionRepository;
    private final AlertRepository alertRepository;
    private final ActivityLogService activityLogService;

    public CameraService(CameraRepository cameraRepository,
                         ClassroomRepository classroomRepository,
                         DetectionRepository detectionRepository,
                         AlertRepository alertRepository,
                         ActivityLogService activityLogService) {
        this.cameraRepository = cameraRepository;
        this.classroomRepository = classroomRepository;
        this.detectionRepository = detectionRepository;
        this.alertRepository = alertRepository;
        this.activityLogService = activityLogService;
    }

    public PageResponse<CameraResponse> list(String search, Long classroomId, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by("name").ascending());

        Specification<Camera> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String like = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("name")), like));
            }
            if (classroomId != null) {
                predicates.add(cb.equal(root.get("classroom").get("id"), classroomId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return PageResponse.from(cameraRepository.findAll(specification, pageable).map(CameraService::toResponse));
    }

    public CameraResponse get(Long id) {
        return toResponse(findCamera(id));
    }

    @Transactional
    public CameraResponse create(CameraRequest request, User actor) {
        Classroom classroom = findClassroom(request.classroomId());

        Camera camera = new Camera();
        camera.setName(request.name().trim());
        camera.setStreamUrl(request.streamUrl().trim());
        camera.setStatus(request.status() == null ? CameraStatus.OFFLINE : request.status());
        camera.setClassroom(classroom);
        cameraRepository.save(camera);

        activityLogService.log(actor, "Added camera " + camera.getName() + " to classroom " + classroom.getName());
        return toResponse(camera);
    }

    @Transactional
    public CameraResponse update(Long id, CameraRequest request, User actor) {
        Camera camera = findCamera(id);
        Classroom classroom = findClassroom(request.classroomId());

        camera.setName(request.name().trim());
        camera.setStreamUrl(request.streamUrl().trim());
        if (request.status() != null) {
            camera.setStatus(request.status());
        }
        camera.setClassroom(classroom);
        cameraRepository.save(camera);

        activityLogService.log(actor, "Updated camera " + camera.getName());
        return toResponse(camera);
    }

    @Transactional
    public void delete(Long id, User actor) {
        Camera camera = findCamera(id);

        if (detectionRepository.existsByCameraId(id) || alertRepository.existsByCameraId(id)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Camera has detection or alert history and cannot be deleted");
        }

        cameraRepository.delete(camera);
        activityLogService.log(actor, "Deleted camera " + camera.getName());
    }

    private Camera findCamera(Long id) {
        return cameraRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Camera not found"));
    }

    private Classroom findClassroom(Long id) {
        return classroomRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Classroom not found"));
    }

    static CameraResponse toResponse(Camera camera) {
        return new CameraResponse(
                camera.getId(),
                camera.getName(),
                camera.getStreamUrl(),
                camera.getStatus(),
                camera.getClassroom() != null ? camera.getClassroom().getId() : null,
                camera.getClassroom() != null ? camera.getClassroom().getName() : null);
    }
}
