package com.codeforge.backend.classroom.dto;

import com.codeforge.backend.classroom.enums.ClassroomRole;
import jakarta.validation.constraints.*;

public record ChangeRoleRequest(@NotNull ClassroomRole role) {}
