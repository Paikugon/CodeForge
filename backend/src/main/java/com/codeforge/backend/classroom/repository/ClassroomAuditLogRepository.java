package com.codeforge.backend.classroom.repository;

import com.codeforge.backend.classroom.dto.ClassroomAuditResponse;
import com.codeforge.backend.classroom.model.ClassroomAuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassroomAuditLogRepository extends JpaRepository<ClassroomAuditLog, Long> {
    List<ClassroomAuditResponse> findTop100ByClassroomIdOrderByIdDesc(long classroomId);
}
