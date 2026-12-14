package com.codeforge.backend.classroom.model;

import com.codeforge.backend.classroom.enums.ClassroomJoinPolicy;
import com.codeforge.backend.classroom.enums.ClassroomStatus;
import com.codeforge.backend.classroom.enums.ClassroomVisibility;
import com.codeforge.backend.classroom.enums.LeaderboardVisibility;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "classrooms")
public class Classroom {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(nullable = false)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 3000)
    private String description;

    @Column(name = "cover_url", length = 500)
    private String coverUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ClassroomVisibility visibility;

    @Enumerated(EnumType.STRING)
    @Column(name = "join_policy", nullable = false, length = 20)
    private ClassroomJoinPolicy joinPolicy;

    private Integer capacity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaderboardVisibility leaderboard;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ClassroomStatus status = ClassroomStatus.ACTIVE;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected Classroom() {}

    public Classroom(String name, String description, String coverUrl, ClassroomVisibility visibility,
                     ClassroomJoinPolicy joinPolicy, Integer capacity, LeaderboardVisibility leaderboard) {
        update(name, description, coverUrl, visibility, joinPolicy, capacity, leaderboard);
    }

    public void update(String name, String description, String coverUrl, ClassroomVisibility visibility,
                       ClassroomJoinPolicy joinPolicy, Integer capacity, LeaderboardVisibility leaderboard) {
        this.name = name.strip();
        this.description = description;
        this.coverUrl = coverUrl;
        this.visibility = visibility;
        this.joinPolicy = joinPolicy;
        this.capacity = capacity;
        this.leaderboard = leaderboard;
    }

    public void setStatus(ClassroomStatus status) {
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public ClassroomVisibility getVisibility() {
        return visibility;
    }

    public ClassroomJoinPolicy getJoinPolicy() {
        return joinPolicy;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public LeaderboardVisibility getLeaderboard() {
        return leaderboard;
    }

    public ClassroomStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
