package com.codeforge.backend.contest;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "contests")
class Contest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(length = 160, nullable = false)
    String title;
    OffsetDateTime startsAt;
    OffsetDateTime endsAt;
    Long creatorId;

    @ElementCollection
    @CollectionTable(name = "contest_problems", joinColumns = @JoinColumn(name = "contest_id"))
    @OrderColumn(name = "position_index")
    @Column(name = "problem_id", nullable = false)
    List<Long> problems = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "contest_entries", joinColumns = @JoinColumn(name = "contest_id"))
    @Column(name = "user_id", nullable = false)
    Set<Long> participants = new HashSet<>();

    String phase(OffsetDateTime now) {
        if (now.isBefore(startsAt)) return "UPCOMING";
        return now.isBefore(endsAt) ? "RUNNING" : "ENDED";
    }
}
