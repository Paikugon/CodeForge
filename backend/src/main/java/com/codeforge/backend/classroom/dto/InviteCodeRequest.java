package com.codeforge.backend.classroom.dto;

import jakarta.validation.constraints.*;

public record InviteCodeRequest(@NotBlank @Size(max = 32) String code) {}
