package com.invigi.repository;

import com.invigi.model.Detection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DetectionRepository extends JpaRepository<Detection, Long> {

    long countBySessionId(Long sessionId);

    boolean existsByCameraId(Long cameraId);

    @Query("select d.objectType, count(d) from Detection d where d.session.id = :sessionId group by d.objectType")
    List<Object[]> countByObjectType(@Param("sessionId") Long sessionId);
}
