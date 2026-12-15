package com.codeforge.backend.classroom.dto;

import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;

public record ClassroomInviteRequest(@Positive Long targetUserId, @Future OffsetDateTime expiresAt,
                                     @Positive Integer maxUses) {}
