package com.codeforge.backend.classroom.dto;

import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.Locale;

public record ClassroomInviteRequest(@Positive Long targetUserId,
                                     @Email @Size(min = 1, max = 255) String targetEmail,
                                     @Future OffsetDateTime expiresAt,
                                     @Positive Integer maxUses) {
    public ClassroomInviteRequest {
        if (targetEmail != null) targetEmail = targetEmail.trim().toLowerCase(Locale.ROOT);
    }

    @AssertTrue
    public boolean isSingleRecipient() {
        return targetUserId == null || targetEmail == null;
    }
}
