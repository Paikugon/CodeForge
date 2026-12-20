package com.codeforge.backend.assignment.model;

import com.codeforge.backend.assignment.dto.AssignmentRequest;
import com.codeforge.backend.assignment.enums.AssignmentAudience;
import com.codeforge.backend.assignment.enums.AssignmentStatus;
import com.codeforge.backend.submission.enums.SubmissionLanguage;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Set;

import static com.codeforge.backend.assignment.enums.AssignmentStatus.*;

@Entity
@Table(name = "assignments")
public class Assignment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private long classroomId;
    @Column(nullable = false)
    private long createdBy;
    @Column(nullable = false)
    private String title;
    @Column(columnDefinition = "TEXT")
    private String description;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AssignmentAudience audience;
    private OffsetDateTime opensAt;
    private OffsetDateTime dueAt;
    private OffsetDateTime closesAt;
    private OffsetDateTime publishedAt;
    private boolean allowLate;
    private Integer maxAttempts;
    private boolean closed;
    private boolean archived;

    @ElementCollection
    @CollectionTable(name = "assignment_recipients", joinColumns = @JoinColumn(name = "assignment_id"))
    @Column(name = "user_id", nullable = false)
    private Set<Long> recipients = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "assignment_languages", joinColumns = @JoinColumn(name = "assignment_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "language", nullable = false, length = 10)
    private Set<SubmissionLanguage> languages = new HashSet<>();

    protected Assignment() {}

    public Assignment(long classroomId, long createdBy, AssignmentRequest input) {
        this.classroomId = classroomId;
        this.createdBy = createdBy;
        update(input);
    }

    public void update(AssignmentRequest input) {
        title = input.title().strip();
        description = input.description();
        audience = input.audience();
        opensAt = input.opensAt();
        dueAt = input.dueAt();
        closesAt = input.closesAt();
        allowLate = input.allowLate();
        maxAttempts = input.maxAttempts();
        recipients.clear();
        recipients.addAll(input.recipientIds());
        languages.clear();
        languages.addAll(input.languages());
    }

    public AssignmentStatus statusAt(OffsetDateTime now) {
        if (publishedAt == null) return DRAFT;
        if (archived) return ARCHIVED;
        if (closed) return CLOSED;
        if (opensAt != null && now.isBefore(opensAt)) return SCHEDULED;
        if (closesAt != null && !now.isBefore(closesAt)) return CLOSED;
        if (dueAt != null && !now.isBefore(dueAt)) return allowLate ? LATE : CLOSED;
        return OPEN;
    }

    public void publish(OffsetDateTime now) { publishedAt = now; }
    public void close() { closed = true; }
    public void reopen(OffsetDateTime deadline) {
        if (deadline != null) {
            // Extend only the expired submission window. Preserve the original late threshold.
            if (closesAt != null) closesAt = deadline;
            if (!allowLate && dueAt != null) dueAt = deadline;
        }
        closed = false;
    }
    public void archive() { closed = true; archived = true; }

    public Long getId() { return id; }
    public long getClassroomId() { return classroomId; }
    public long getCreatedBy() { return createdBy; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public AssignmentAudience getAudience() { return audience; }
    public OffsetDateTime getOpensAt() { return opensAt; }
    public OffsetDateTime getDueAt() { return dueAt; }
    public OffsetDateTime getClosesAt() { return closesAt; }
    public boolean isAllowLate() { return allowLate; }
    public Integer getMaxAttempts() { return maxAttempts; }
    public Set<Long> getRecipients() { return recipients; }
    public Set<SubmissionLanguage> getLanguages() { return languages; }
}
