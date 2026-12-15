package com.codeforge.backend.classroom.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "classroom_join_requests", uniqueConstraints = @UniqueConstraint(columnNames = {"classroom_id", "user_id"}))
public class ClassroomJoinRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(nullable = false)
    private Long id;

    @Column(name = "classroom_id", nullable = false)
    private long classroomId;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected ClassroomJoinRequest() {}

    public ClassroomJoinRequest(long classroomId, long userId) {
        this.classroomId = classroomId;
        this.userId = userId;
    }

    public long getUserId() {
        return userId;
    }
}
