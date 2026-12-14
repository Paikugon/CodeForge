package com.codeforge.backend.classroom.dto;

import java.time.OffsetDateTime;

public record ClassroomAuditResponse(long id, long actorId, String action, Long targetId, OffsetDateTime createdAt) {}
