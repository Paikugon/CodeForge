package com.codeforge.backend.classroom.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "classroom_audit_logs")
public class ClassroomAuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(nullable = false)
    private Long id;

    @Column(name = "classroom_id", nullable = false)
    private long classroomId;

    @Column(name = "actor_id", nullable = false)
    private long actorId;

    @Column(nullable = false, length = 60)
    private String action;

    @Column(name = "target_id")
    private Long targetId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected ClassroomAuditLog() {}

    public ClassroomAuditLog(long classroomId, long actorId, String action, Long targetId) {
        this.classroomId = classroomId;
        this.actorId = actorId;
        this.action = action;
        this.targetId = targetId;
    }
}
