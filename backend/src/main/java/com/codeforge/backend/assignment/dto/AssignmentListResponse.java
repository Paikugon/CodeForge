package com.codeforge.backend.assignment.dto;

import com.codeforge.backend.assignment.enums.AssignmentStatus;
import com.codeforge.backend.assignment.model.Assignment;
import java.time.OffsetDateTime;

public record AssignmentListResponse(long id, long classroomId, String title, AssignmentStatus status,
                                     OffsetDateTime opensAt, OffsetDateTime dueAt, OffsetDateTime closesAt,
                                     boolean allowLate) {
    public static AssignmentListResponse from(Assignment a, OffsetDateTime now) {
        return new AssignmentListResponse(a.getId(), a.getClassroomId(), a.getTitle(), a.statusAt(now),
                a.getOpensAt(), a.getDueAt(), a.getClosesAt(), a.isAllowLate());
    }
}
