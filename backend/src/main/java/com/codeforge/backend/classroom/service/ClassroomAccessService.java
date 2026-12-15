package com.codeforge.backend.classroom.service;

import com.codeforge.backend.classroom.enums.ClassroomRole;
import com.codeforge.backend.classroom.enums.ClassroomStatus;
import com.codeforge.backend.classroom.model.Classroom;
import com.codeforge.backend.classroom.model.ClassroomMember;
import com.codeforge.backend.classroom.model.ClassroomMemberId;
import com.codeforge.backend.classroom.repository.ClassroomMemberRepository;
import com.codeforge.backend.classroom.repository.ClassroomRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import static com.codeforge.backend.classroom.enums.ClassroomRole.*;
import static org.springframework.http.HttpStatus.*;

@Service
public class ClassroomAccessService {
    private final ClassroomRepository repository;

    private final ClassroomMemberRepository members;

    ClassroomAccessService(ClassroomRepository repository, ClassroomMemberRepository members) {
        this.members = members;
        this.repository = repository;
    }

    Classroom room(long id, boolean lock) {
        return (lock ? repository.findByIdForUpdate(id) : repository.findById(id))
                .filter(c -> c.getStatus() != ClassroomStatus.DELETED)
                .orElseThrow(ClassroomAccessService::missing);
    }

    ClassroomMember member(long id, long user) {
        return members.findById(new ClassroomMemberId(id, user)).orElse(null);
    }

    ClassroomRole role(long id, long user) {
        ClassroomMember m = member(id, user);
        return m != null && m.getState().equals("ACTIVE") ? m.getRole() : null;
    }

    public boolean canManage(long id, Long user) {
        if (user == null) return false;
        ClassroomRole role = role(id, user);
        return (role == OWNER || role == TEACHER) && repository.findById(id)
                .filter(c -> c.getStatus() == ClassroomStatus.ACTIVE || c.getStatus() == ClassroomStatus.ARCHIVED)
                .isPresent();
    }

    public ClassroomRole requireMember(long id, long user) {
        Classroom room = room(id, false);
        ClassroomRole role = role(id, user);
        if (role == null || room.getStatus() == ClassroomStatus.SUSPENDED) throw denied();
        return role;
    }

    public ClassroomRole manager(long id, long user) {
        ClassroomRole role = requireMember(id, user);
        if (role != OWNER && role != TEACHER) throw denied();
        return role;
    }

    public Classroom active(long id) {
        Classroom room = room(id, true);
        if (room.getStatus() != ClassroomStatus.ACTIVE) throw conflict("INACTIVE");
        return room;
    }

    static ResponseStatusException missing() {
        return new ResponseStatusException(NOT_FOUND, "CODE_CLASSROOM_NOT_FOUND");
    }

    static ResponseStatusException denied() {
        return new ResponseStatusException(FORBIDDEN, "CODE_CLASSROOM_FORBIDDEN");
    }

    static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(CONFLICT, "CODE_CLASSROOM_" + reason);
    }
}
