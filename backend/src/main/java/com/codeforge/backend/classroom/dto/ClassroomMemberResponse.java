package com.codeforge.backend.classroom.dto;

import com.codeforge.backend.classroom.enums.ClassroomRole;

public record ClassroomMemberResponse(long userId, String username, ClassroomRole role, String state) {}
