package com.invigi.repository;

import com.invigi.model.Classroom;
import com.invigi.model.ClassroomStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ClassroomRepository extends JpaRepository<Classroom, Long>, JpaSpecificationExecutor<Classroom> {

    boolean existsByNameIgnoreCase(String name);

    long countByStatus(ClassroomStatus status);
}
