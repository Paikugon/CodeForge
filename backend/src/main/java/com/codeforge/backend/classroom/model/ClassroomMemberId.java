package com.codeforge.backend.classroom.model;

import java.io.Serializable;

public record ClassroomMemberId(long classroomId, long userId) implements Serializable {}
