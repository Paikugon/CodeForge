package com.codeforge.backend.problem.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import com.codeforge.backend.problem.enums.ProblemDifficulty;
import com.codeforge.backend.tag.model.Tag;
import com.codeforge.backend.user.model.User;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.enums.SyncStatus;

@Entity
@Table(name = "problems")
public class Problem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private OffsetDateTime reviewedAt;

    @Column(name = "review_token")
    private UUID reviewToken;

    @Column(name = "review_note", columnDefinition = "TEXT")
    private String reviewNote;

    @Column(nullable = false, unique = true)
    private String slug;

    @Column(name = "revision_of", unique = true)
    private Long revisionOf;

    @Column(name = "proposed_slug")
    private String proposedSlug;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "time_limit_ms", nullable = false)
    private Integer timeLimitMs = 1000;

    @Column(name = "memory_limit_mb", nullable = false)
    private Integer memoryLimitMb = 256;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Generated(event = { EventType.INSERT, EventType.UPDATE })
    @Column(name = "updated_at", insertable = false, updatable = false)
    private OffsetDateTime updatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty", nullable = false, length = 20)
    private ProblemDifficulty difficulty;

    @Column(name = "spj_enabled", nullable = false)
    private boolean spjEnabled = false;

    @Column(name = "spj_source", columnDefinition = "TEXT")
    private String spjSource;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ProblemStatus status = ProblemStatus.DRAFT;

    @Column(name = "classroom_id", updatable = false)
    private Long classroomId;

    public Long getClassroomId() {
        return classroomId;
    }

    public boolean availableForAssignment(long roomId) {
        if (revisionOf != null) return false;
        return classroomId == null ? status == ProblemStatus.PUBLISHED
                : classroomId == roomId && status == ProblemStatus.READY;
    }

    public boolean isClassroomProblem() {
        return classroomId != null;
    }

    public void assignToClassroom(long classroomId) {
        if (id != null || createdBy == null) throw new IllegalStateException("Classroom drafts require an author");
        this.classroomId = classroomId;
    }

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "problem_tags", joinColumns = @JoinColumn(name = "problem_id"), inverseJoinColumns = @JoinColumn(name = "tag_id"))
    private Set<Tag> tags = new LinkedHashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "sync_status", nullable = false, length = 16)
    private SyncStatus syncStatus = SyncStatus.PENDING;

    @Column(name = "last_sync_at")
    private Instant lastSyncAt;

    @Column(name = "active_test_case_directory_id")
    private String activeTestCaseDirectoryId;

    @Column(name = "active_spj_source", columnDefinition = "TEXT")
    private String activeSpjSource;

    protected Problem() {
    }

    public Problem(
            String title,
            String slug,
            String description,
            Integer timeLimitMs,
            Integer memoryLimitMb,
            ProblemDifficulty difficulty) {
        this.title = title;
        this.slug = slug;
        this.description = description;
        this.timeLimitMs = timeLimitMs;
        this.memoryLimitMb = memoryLimitMb;
        this.difficulty = difficulty;
    }

    public Problem(
            String title,
            String slug,
            String description,
            Integer timeLimitMs,
            Integer memoryLimitMb) {
        this(title, slug, description, timeLimitMs, memoryLimitMb, ProblemDifficulty.EASY);
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(User createdBy) {
        this.createdBy = createdBy;
    }

    public String getSlug() {
        return slug;
    }

    public Long getRevisionOf() {
        return revisionOf;
    }

    public void setRevisionOf(Long revisionOf) {
        this.revisionOf = revisionOf;
    }

    public String getProposedSlug() {
        return proposedSlug;
    }

    public void setProposedSlug(String proposedSlug) {
        this.proposedSlug = proposedSlug;
    }

    public String getDescription() {
        return description;
    }

    public Integer getTimeLimitMs() {
        return timeLimitMs;
    }

    public Integer getMemoryLimitMb() {
        return memoryLimitMb;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public ProblemDifficulty getDifficulty() {
        return difficulty;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setTimeLimitMs(Integer timeLimitMs) {
        this.timeLimitMs = timeLimitMs;
    }

    public void setMemoryLimitMb(Integer memoryLimitMb) {
        this.memoryLimitMb = memoryLimitMb;
    }

    public void setDifficulty(ProblemDifficulty difficulty) {
        this.difficulty = difficulty;
    }

    public boolean isSpjEnabled() {
        return spjEnabled;
    }

    public void setSpjEnabled(boolean spjEnabled) {
        this.spjEnabled = spjEnabled;
    }

    public String getSpjSource() {
        return spjSource;
    }

    public void setSpjSource(String spjSource) {
        this.spjSource = spjSource;
    }

    public Set<Tag> getTags() {
        return tags;
    }

    public void addTag(Tag tag) {
        tags.add(Objects.requireNonNull(tag));
    }

    public void removeTag(Tag tag) {
        tags.remove(tag);
    }

    public boolean isTestCasesSynced() {
        return syncStatus == SyncStatus.SYNCED;
    }

    public SyncStatus getSyncStatus() {
        return syncStatus;
    }

    public void markTestCasesPending() {
        syncStatus = SyncStatus.PENDING;
    }

    public Instant getLastSyncAt() {
        return lastSyncAt;
    }

    public void finishTestCaseSync(SyncStatus status, Instant finishedAt) {
        syncStatus = status;
        lastSyncAt = finishedAt;
    }

    public String getActiveTestCaseDirectoryId() {
        return activeTestCaseDirectoryId;
    }

    public void setActiveTestCaseDirectoryId(String activeTestCaseDirectoryId) {
        this.activeTestCaseDirectoryId = activeTestCaseDirectoryId;
    }

    public String getActiveSpjSource() {
        return activeSpjSource;
    }

    public void setActiveSpjSource(String activeSpjSource) {
        this.activeSpjSource = activeSpjSource;
    }

    public ProblemStatus getStatus() {
        return status;
    }

    public void setStatus(ProblemStatus status) {
        this.status = status;
    }

    public User getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(User reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public OffsetDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(OffsetDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public UUID getReviewToken() {
        return reviewToken;
    }

    public void setReviewToken(UUID reviewToken) {
        this.reviewToken = reviewToken;
    }

    public String getReviewNote() {
        return reviewNote;
    }

    public void setReviewNote(String reviewNote) {
        this.reviewNote = reviewNote;
    }
}
