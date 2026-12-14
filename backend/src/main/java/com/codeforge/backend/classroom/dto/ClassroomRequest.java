package com.codeforge.backend.classroom.dto;

import com.codeforge.backend.classroom.enums.ClassroomJoinPolicy;
import com.codeforge.backend.classroom.enums.ClassroomVisibility;
import com.codeforge.backend.classroom.enums.LeaderboardVisibility;
import jakarta.validation.constraints.*;

public record ClassroomRequest(@NotBlank @Size(max = 120) String name,
                               @Size(max = 3000) String description,
                               @Size(max = 500) String coverUrl,
                               ClassroomVisibility visibility, ClassroomJoinPolicy joinPolicy,
                               @Positive Integer capacity, LeaderboardVisibility leaderboard) {}
