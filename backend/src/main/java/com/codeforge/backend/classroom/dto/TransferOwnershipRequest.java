package com.codeforge.backend.classroom.dto;

import jakarta.validation.constraints.*;

public record TransferOwnershipRequest(@Positive long userId) {}
