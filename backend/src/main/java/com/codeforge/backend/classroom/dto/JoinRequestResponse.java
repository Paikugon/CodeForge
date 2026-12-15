package com.codeforge.backend.classroom.dto;

import java.time.OffsetDateTime;

public record JoinRequestResponse(long id, long userId, String username, OffsetDateTime createdAt) {}
