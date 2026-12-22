package com.codeforge.backend.classroom.dto;

import com.codeforge.backend.classroom.enums.ClassroomRole;
import com.codeforge.backend.classroom.model.Classroom;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record ClassroomDetail(@JsonUnwrapped Classroom classroom, ClassroomRole myRole, boolean joinPending) {}
