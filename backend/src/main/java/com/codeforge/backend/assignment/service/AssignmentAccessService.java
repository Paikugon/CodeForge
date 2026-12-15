package com.codeforge.backend.assignment.service;

import com.codeforge.backend.assignment.enums.AssignmentAudience;
import com.codeforge.backend.assignment.model.Assignment;
import com.codeforge.backend.assignment.repository.AssignmentRepository;
import com.codeforge.backend.classroom.enums.ClassroomRole;
import com.codeforge.backend.classroom.service.ClassroomAccessService;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import static com.codeforge.backend.assignment.enums.AssignmentStatus.*;
import static org.springframework.http.HttpStatus.*;

@Service
public class AssignmentAccessService {
    private final ClassroomAccessService classrooms;
    private final AssignmentRepository assignments;

    AssignmentAccessService(ClassroomAccessService classrooms, AssignmentRepository assignments) {
        this.classrooms = classrooms;
        this.assignments = assignments;
    }

    public void requireManager(long classroomId, long user) {
        classrooms.active(classroomId);
        classrooms.manager(classroomId, user);
    }

    // Serialize mutations with membership changes. Read the entity only after the class lock.
    public Assignment forUpdate(long id, long user) {
        long classroomId = assignments.findClassroomId(id).orElseThrow(AssignmentAccessService::missing);
        requireManager(classroomId, user);
        return assignments.findById(id).orElseThrow(AssignmentAccessService::missing);
    }

    public boolean staff(long classroomId, long user) {
        return classrooms.requireMember(classroomId, user) != ClassroomRole.STUDENT;
    }

    public record View(Assignment assignment, boolean staff, boolean showContent) {}

    public View view(long id, long user, OffsetDateTime now) {
        Assignment a = assignments.findById(id).orElseThrow(AssignmentAccessService::missing);
        boolean staff = staff(a.getClassroomId(), user);
        var status = a.statusAt(now);
        if (!staff && (status == DRAFT || (a.getAudience() == AssignmentAudience.SELECTED_MEMBERS
                && !a.getRecipients().contains(user)))) throw missing();
        return new View(a, staff, staff || status != SCHEDULED);
    }

    static ResponseStatusException missing() {
        return new ResponseStatusException(NOT_FOUND, "CODE_ASSIGNMENT_NOT_FOUND");
    }

    static ResponseStatusException conflict() {
        return new ResponseStatusException(CONFLICT, "CODE_INVALID_ASSIGNMENT_STATUS");
    }
}
