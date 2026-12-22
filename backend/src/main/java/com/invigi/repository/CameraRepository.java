package com.invigi.repository;

import com.invigi.model.Camera;
import com.invigi.model.CameraStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface CameraRepository extends JpaRepository<Camera, Long>, JpaSpecificationExecutor<Camera> {

    long countByClassroomId(Long classroomId);

    long countByStatus(CameraStatus status);

    boolean existsByClassroomId(Long classroomId);

    List<Camera> findByClassroomIdOrderByNameAsc(Long classroomId);
}
