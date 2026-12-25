package com.codeforge.backend.classroom.service;

import com.codeforge.backend.classroom.dto.ClassroomDetail;
import com.codeforge.backend.classroom.dto.AdmissionResponse;
import com.codeforge.backend.classroom.dto.ClassroomAuditResponse;
import com.codeforge.backend.classroom.dto.ClassroomInviteRequest;
import com.codeforge.backend.classroom.dto.ClassroomMemberResponse;
import com.codeforge.backend.classroom.dto.ClassroomRequest;
import com.codeforge.backend.classroom.dto.JoinRequestResponse;
import com.codeforge.backend.classroom.enums.ClassroomJoinPolicy;
import com.codeforge.backend.classroom.enums.ClassroomRole;
import com.codeforge.backend.classroom.enums.ClassroomStatus;
import com.codeforge.backend.classroom.enums.ClassroomVisibility;
import com.codeforge.backend.classroom.enums.LeaderboardVisibility;
import com.codeforge.backend.classroom.enums.MemberAction;
import com.codeforge.backend.classroom.model.Classroom;
import com.codeforge.backend.classroom.model.ClassroomAuditLog;
import com.codeforge.backend.classroom.model.ClassroomInvite;
import com.codeforge.backend.classroom.model.ClassroomJoinRequest;
import com.codeforge.backend.classroom.model.ClassroomMember;
import com.codeforge.backend.classroom.repository.ClassroomAuditLogRepository;
import com.codeforge.backend.classroom.repository.ClassroomInviteRepository;
import com.codeforge.backend.classroom.repository.ClassroomJoinRequestRepository;
import com.codeforge.backend.classroom.repository.ClassroomMemberRepository;
import com.codeforge.backend.classroom.repository.ClassroomRepository;
import com.codeforge.backend.user.repository.UserRepository;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.codeforge.backend.classroom.enums.ClassroomRole.*;
import static com.codeforge.backend.classroom.enums.ClassroomStatus.*;
import static com.codeforge.backend.classroom.service.ClassroomAccessService.*;

@Service
@Transactional
public class ClassroomService {
    private final ClassroomRepository repository;
    private final ClassroomAccessService access;

    private final ClassroomMemberRepository members;
    private final ClassroomInviteRepository invites;
    private final ClassroomJoinRequestRepository requests;
    private final ClassroomAuditLogRepository audit;
    private final UserRepository users;

    ClassroomService(ClassroomRepository repository, ClassroomAccessService access,
                     ClassroomMemberRepository members, ClassroomInviteRepository invites,
                     ClassroomJoinRequestRepository requests, ClassroomAuditLogRepository audit,
                     UserRepository users) {
        this.members = members;
        this.invites = invites;
        this.requests = requests;
        this.audit = audit;
        this.users = users;
        this.repository = repository;
        this.access = access;
    }

    private void log(long id, long actor, String action, Long target) {
        audit.save(new ClassroomAuditLog(id, actor, action, target));
    }

    private boolean enabled(long user) {
        return users.findById(user).map(account -> account.isEnabled()).orElse(false);
    }

    public Classroom create(long user, ClassroomRequest s) {
        Classroom room = repository.save(new Classroom(s.name(), s.description(), s.coverUrl(),
                Objects.requireNonNullElse(s.visibility(), ClassroomVisibility.PRIVATE),
                Objects.requireNonNullElse(s.joinPolicy(), ClassroomJoinPolicy.INVITE_ONLY), s.capacity(),
                Objects.requireNonNullElse(s.leaderboard(), LeaderboardVisibility.DISABLED)));
        long id = room.getId();
        members.save(new ClassroomMember(id, user, OWNER));
        log(id, user, "CREATE", null);
        return room;
    }

    public Page<Classroom> browse(String search, Pageable pageable) {
        return repository.browse("%" + search + "%", pageable);
    }

    public Page<Classroom> mine(long user, Pageable pageable) {
        return repository.mine(user, pageable);
    }

    public ClassroomDetail detail(long id, long user) {
        Classroom room = access.room(id, false);
        if (room.getStatus() == SUSPENDED) throw missing();
        var role = access.role(id, user);
        if (role == null && (room.getStatus() != ACTIVE
                || (room.getVisibility() == ClassroomVisibility.PRIVATE && !invited(id, user)))) throw missing();
        return new ClassroomDetail(room, role, role == null && user > 0
                && requests.existsByClassroomIdAndUserId(id, user));
    }

    public Classroom update(long id, long user, ClassroomRequest s) {
        Classroom c = access.active(id);
        ClassroomRole role = access.manager(id, user);
        var visibility = Objects.requireNonNullElse(s.visibility(), c.getVisibility());
        var policy = Objects.requireNonNullElse(s.joinPolicy(), c.getJoinPolicy());
        var board = Objects.requireNonNullElse(s.leaderboard(), c.getLeaderboard());
        Integer capacity = role == TEACHER && s.capacity() == null ? c.getCapacity() : s.capacity();
        if (role != OWNER && (visibility != c.getVisibility() || policy != c.getJoinPolicy()
                || board != c.getLeaderboard() || !Objects.equals(capacity, c.getCapacity()))) throw denied();
        if (capacity != null && members.countByClassroomIdAndState(id, "ACTIVE") > capacity) throw conflict("FULL");
        c.update(s.name(), s.description(), s.coverUrl(), visibility, policy, capacity, board);
        log(id, user, "UPDATE", null);
        return c;
    }

    public void transition(long id, long user, ClassroomStatus next, boolean moderation) {
        Classroom room = access.room(id, true);
        ClassroomStatus current = room.getStatus();
        if (moderation) {
            if ((next == SUSPENDED && current != ACTIVE) || (next == ACTIVE && current != SUSPENDED)
                    || (next != ACTIVE && next != SUSPENDED)) throw conflict("INVALID_STATUS");
        } else {
            if (access.role(id, user) != OWNER || current == SUSPENDED || next == SUSPENDED) throw denied();
            if (next == current) throw conflict("INVALID_STATUS");
        }
        room.setStatus(next);
        log(id, user, next.name(), null);
    }

    public Page<ClassroomMemberResponse> members(long id, long user, Pageable pageable) {
        ClassroomRole role = access.requireMember(id, user);
        return members.members(id, role == OWNER || role == TEACHER, pageable);
    }

    public void changeRole(long id, long user, long target, ClassroomRole role) {
        access.active(id);
        if (access.role(id, user) != OWNER || role == OWNER || user == target) throw denied();
        if (access.role(id, target) == null) throw missing();
        access.member(id, target).changeRole(role);
        log(id, user, "ROLE_" + role, target);
    }

    public void transfer(long id, long user, long target) {
        access.active(id);
        if (access.role(id, user) != OWNER || user == target) throw denied();
        if (access.role(id, target) == null || !enabled(target)) throw missing();
        access.member(id, user).changeRole(TEACHER);
        // Free the unique owner slot before assigning it to the new owner.
        members.flush();
        access.member(id, target).changeRole(OWNER);
        log(id, user, "TRANSFER", target);
    }

    public void memberAction(long id, long user, long target, MemberAction action) {
        access.active(id);
        ClassroomMember m = access.member(id, target);
        if (action == MemberAction.LEAVE) {
            if (user != target || access.requireMember(id, user) == OWNER) throw denied();
        } else {
            ClassroomRole manager = access.manager(id, user);
            if (user == target || (m != null && (m.getRole() == OWNER ||
                    (manager == TEACHER && m.getRole() != STUDENT)))) throw denied();
        }
        if (m == null) throw missing();
        if (action == MemberAction.UNBAN ? !m.getState().equals("BANNED") : !m.getState().equals("ACTIVE"))
            throw conflict("INVALID_MEMBER_STATE");
        String state = switch (action) {
            case LEAVE -> "LEFT";
            case BAN -> "BANNED";
            case REMOVE, UNBAN -> "REMOVED";
        };
        m.reset(state);
        invites.findByClassroomIdAndTargetUserIdAndRevokedFalse(id, target).forEach(invite -> invite.revoke());
        log(id, user, action.name(), target);
    }

    private boolean invited(long id, long user) {
        return invites.findByClassroomIdAndTargetUserIdAndRevokedFalse(id, user).stream()
                .anyMatch(i -> i.availability(user) == ClassroomInvite.Availability.VALID);
    }

    public ClassroomInvite invite(long id, long user, ClassroomInviteRequest input) {
        access.active(id);
        access.manager(id, user);
        Long target = input.targetUserId();
        if (input.targetEmail() != null) {
            target = users.findByEmail(input.targetEmail()).filter(account -> account.isEnabled()).map(account -> account.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "CODE_CLASSROOM_RECIPIENT_NOT_FOUND"));
        } else if (target != null && !enabled(target)) {
            throw missing();
        }
        Integer limit = input.maxUses();
        if (target != null) {
            checkApplicant(id, target);
            limit = 1;
        }
        String code = UUID.randomUUID().toString().replace("-", "");
        ClassroomInvite invite = invites.save(new ClassroomInvite(id, code, target, input.expiresAt(), limit));
        log(id, user, "INVITE", invite.getId());
        return invite;
    }

    private ClassroomInvite byCode(String code) {
        return invites.findByCode(code).orElseThrow(ClassroomAccessService::missing);
    }

    public Page<ClassroomInvite> inbox(long user, Pageable pageable) {
        return invites.inbox(user, OffsetDateTime.now(), pageable);
    }

    public Page<ClassroomInvite> invites(long id, long user, Pageable pageable) {
        access.manager(id, user);
        return invites.findByClassroomIdOrderByIdDesc(id, pageable);
    }

    public void revoke(long id, long user, long key) {
        access.active(id);
        access.manager(id, user);
        invites.findByClassroomIdAndId(id, key).orElseThrow(ClassroomAccessService::missing).revoke();
        log(id, user, "REVOKE", key);
    }

    private void checkApplicant(long id, long user) {
        ClassroomMember m = access.member(id, user);
        if (m == null) return;
        if (m.getState().equals("BANNED")) throw denied();
        if (m.getState().equals("ACTIVE")) throw conflict("ALREADY_MEMBER");
    }

    // All admission paths hold the classroom row lock until the transaction commits.
    private AdmissionResponse admit(Classroom c, long actor, long user, String action) {
        long id = c.getId();
        checkApplicant(id, user);
        if (c.getCapacity() != null && members.countByClassroomIdAndState(id, "ACTIVE") >= c.getCapacity()) throw conflict("FULL");
        ClassroomMember member = access.member(id, user);
        if (member == null) members.save(new ClassroomMember(id, user, STUDENT));
        else member.reset("ACTIVE");
        requests.deleteByClassroomIdAndUserId(id, user);
        log(id, actor, action, user);
        return new AdmissionResponse(id, "ACTIVE");
    }

    private void requireUsable(ClassroomInvite invite, long user) {
        var state = invite.availability(user);
        if (state == ClassroomInvite.Availability.WRONG_RECIPIENT) throw denied();
        if (state != ClassroomInvite.Availability.VALID) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "CODE_CLASSROOM_INVITE_" + state.name());
        }
    }

    public Classroom preview(String code, long user) {
        ClassroomInvite invite = byCode(code);
        requireUsable(invite, user);
        Classroom room = access.room(invite.getClassroomId(), false);
        if (room.getStatus() != ACTIVE) throw missing();
        checkApplicant(room.getId(), user);
        return room;
    }

    public AdmissionResponse redeem(String code, long user) {
        // Load only the ID before locking so the persistence context cannot cache stale usage.
        long id = invites.findRoomIdByCode(code).orElseThrow(ClassroomAccessService::missing);
        Classroom c = access.active(id);
        ClassroomInvite invite = byCode(code);
        requireUsable(invite, user);
        AdmissionResponse result = admit(c, user, user, "JOIN_BY_CODE");
        invite.consume();
        return result;
    }

    public AdmissionResponse join(long id, long user) {
        Classroom room = access.active(id);
        if (room.getVisibility() == ClassroomVisibility.PRIVATE || room.getJoinPolicy() == ClassroomJoinPolicy.INVITE_ONLY) throw denied();
        if (room.getJoinPolicy() == ClassroomJoinPolicy.OPEN) return admit(room, user, user, "JOIN");
        checkApplicant(id, user);
        if (requests.existsByClassroomIdAndUserId(id, user)) throw conflict("ALREADY_REQUESTED");
        requests.save(new ClassroomJoinRequest(id, user));
        log(id, user, "REQUEST", user);
        return new AdmissionResponse(id, "PENDING");
    }

    public Page<JoinRequestResponse> requests(long id, long user, Pageable pageable) {
        access.manager(id, user);
        return requests.requests(id, pageable);
    }

    public void decide(long id, long user, long request, boolean approve) {
        Classroom room = access.active(id);
        access.manager(id, user);
        ClassroomJoinRequest pending = requests.findByClassroomIdAndId(id, request)
                .orElseThrow(ClassroomAccessService::missing);
        long target = pending.getUserId();
        if (approve) {
            if (!enabled(target)) throw missing();
            admit(room, user, target, "APPROVE");
        } else {
            requests.delete(pending);
            log(id, user, "REJECT", target);
        }
    }

    public Page<ClassroomAuditResponse> events(long id, long user, Pageable pageable) {
        if (access.requireMember(id, user) != OWNER) throw denied();
        return audit.findByClassroomIdOrderByIdDesc(id, pageable);
    }
}
