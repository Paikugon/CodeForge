package com.codeforge.backend.classroom.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "classroom_invites")
public class ClassroomInvite {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(nullable = false)
    private Long id;

    @Column(name = "classroom_id", nullable = false)
    private long classroomId;

    @Column(nullable = false, length = 32, unique = true)
    private String code;

    @Column(name = "target_user_id")
    private Long targetUserId;

    @Column(name = "expires_at")
    private OffsetDateTime expiresAt;

    @Column(name = "max_uses")
    private Integer maxUses;

    @Column(nullable = false)
    private int uses;

    @Column(nullable = false)
    private boolean revoked;

    protected ClassroomInvite() {}

    public ClassroomInvite(long classroomId, String code, Long targetUserId, OffsetDateTime expiresAt, Integer maxUses) {
        this.classroomId = classroomId;
        this.code = code;
        this.targetUserId = targetUserId;
        this.expiresAt = expiresAt;
        this.maxUses = maxUses;
    }

    public void revoke() {
        revoked = true;
    }

    public void consume() {
        uses++;
    }

    public enum Availability { VALID, WRONG_RECIPIENT, REVOKED, EXPIRED, EXHAUSTED }

    public Availability availability(long user) {
        if (targetUserId != null && targetUserId != user) return Availability.WRONG_RECIPIENT;
        if (revoked) return Availability.REVOKED;
        if (expiresAt != null && !expiresAt.isAfter(OffsetDateTime.now())) return Availability.EXPIRED;
        if (maxUses != null && uses >= maxUses) return Availability.EXHAUSTED;
        return Availability.VALID;
    }

    public Long getId() {
        return id;
    }

    public long getClassroomId() {
        return classroomId;
    }

    public String getCode() {
        return code;
    }

    public Long getTargetUserId() {
        return targetUserId;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }

    public Integer getMaxUses() {
        return maxUses;
    }

    public int getUses() {
        return uses;
    }

    public boolean isRevoked() {
        return revoked;
    }
}
