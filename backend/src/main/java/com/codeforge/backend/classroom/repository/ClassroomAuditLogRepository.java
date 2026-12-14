package com.codeforge.backend.classroom.repository;

import com.codeforge.backend.classroom.dto.ClassroomAuditResponse;
import com.codeforge.backend.classroom.model.ClassroomAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassroomAuditLogRepository extends JpaRepository<ClassroomAuditLog, Long> {
    Page<ClassroomAuditResponse> findByClassroomIdOrderByIdDesc(long classroomId, Pageable pageable);
}
