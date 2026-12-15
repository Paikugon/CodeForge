package com.codeforge.backend.classroom.model;

import com.codeforge.backend.classroom.enums.ClassroomRole;
import jakarta.persistence.*;

@Entity
@Table(name = "classroom_members", uniqueConstraints = @UniqueConstraint(columnNames = {"classroom_id", "owner_slot"}))
@IdClass(ClassroomMemberId.class)
public class ClassroomMember {
    @Id
    @Column(name = "classroom_id", nullable = false)
    private long classroomId;

    @Id
    @Column(name = "user_id", nullable = false)
    private long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ClassroomRole role;

    @Column(nullable = false, length = 10)
    private String state = "ACTIVE";

    @Column(name = "owner_slot")
    private Integer ownerSlot;

    protected ClassroomMember() {}

    public ClassroomMember(long classroomId, long userId, ClassroomRole role) {
        this.classroomId = classroomId;
        this.userId = userId;
        changeRole(role);
    }

    public void changeRole(ClassroomRole role) {
        this.role = role;
        this.ownerSlot = role == ClassroomRole.OWNER ? 1 : null;
    }

    public void reset(String state) {
        this.state = state;
        changeRole(ClassroomRole.STUDENT);
    }

    public long getUserId() {
        return userId;
    }

    public ClassroomRole getRole() {
        return role;
    }

    public String getState() {
        return state;
    }
}
