package com.codeforge.backend.classroom.controller;

import com.codeforge.backend.classroom.dto.ClassroomDetail;
import com.codeforge.backend.classroom.dto.AdmissionResponse;
import com.codeforge.backend.classroom.dto.ChangeRoleRequest;
import com.codeforge.backend.classroom.dto.ClassroomAuditResponse;
import com.codeforge.backend.classroom.dto.ClassroomInviteRequest;
import com.codeforge.backend.classroom.dto.ClassroomMemberResponse;
import com.codeforge.backend.classroom.dto.ClassroomRequest;
import com.codeforge.backend.classroom.dto.InviteCodeRequest;
import com.codeforge.backend.classroom.dto.JoinRequestResponse;
import com.codeforge.backend.classroom.dto.TransferOwnershipRequest;
import com.codeforge.backend.classroom.model.Classroom;
import com.codeforge.backend.classroom.model.ClassroomInvite;
import com.codeforge.backend.classroom.service.ClassroomService;
import com.codeforge.backend.common.pagination.PaginationValidator;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import static com.codeforge.backend.classroom.enums.ClassroomStatus.*;
import static com.codeforge.backend.classroom.enums.MemberAction.*;

@RestController
@RequestMapping("/api/classrooms")
public class ClassroomController {
    private final ClassroomService service;

    ClassroomController(ClassroomService service) {
        this.service = service;
    }

    private long user(Jwt jwt) {
        return jwt == null ? -1 : Long.parseLong(jwt.getSubject());
    }

    private Pageable pagination(String page, String size) {
        PaginationValidator.validate(page, size, 100);
        int number = page == null ? 0 : Integer.parseInt(page);
        int limit = size == null ? 20 : Integer.parseInt(size);
        if ((long) number * limit > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("CODE_INVALID_PAGE_PARAMETER");
        }
        return PageRequest.of(number, limit);
    }

    @GetMapping
    public Page<Classroom> browse(@RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        return service.browse(search, pagination(page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Classroom create(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ClassroomRequest input) {
        return service.create(user(jwt), input);
    }

    @GetMapping("/me")
    public Page<Classroom> mine(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        return service.mine(user(jwt), pagination(page, size));
    }

    @GetMapping("/{id}")
    public ClassroomDetail detail(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt) {
        return service.detail(id, user(jwt));
    }

    @PutMapping("/{id}")
    public Classroom update(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ClassroomRequest input) {
        return service.update(id, user(jwt), input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt) {
        service.transition(id, user(jwt), DELETED, false);
    }

    @PostMapping("/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt) {
        service.transition(id, user(jwt), ARCHIVED, false);
    }

    @PostMapping("/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restore(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt) {
        service.transition(id, user(jwt), ACTIVE, false);
    }

    @PostMapping("/{id}/suspend")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void suspend(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt) {
        service.transition(id, user(jwt), SUSPENDED, true);
    }

    @PostMapping("/{id}/unsuspend")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsuspend(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt) {
        service.transition(id, user(jwt), ACTIVE, true);
    }

    @GetMapping("/{id}/members")
    public Page<ClassroomMemberResponse> members(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        return service.members(id, user(jwt), pagination(page, size));
    }

    @PostMapping("/{id}/transfer-ownership")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transfer(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TransferOwnershipRequest input) {
        service.transfer(id, user(jwt), input.userId());
    }

    @PatchMapping("/{id}/members/{target}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeRole(@PathVariable long id,
            @PathVariable long target,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangeRoleRequest input) {
        service.changeRole(id, user(jwt), target, input.role());
    }

    @PostMapping("/{id}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt) {
        service.memberAction(id, user(jwt), user(jwt), LEAVE);
    }

    @DeleteMapping("/{id}/members/{target}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable long id,
            @PathVariable long target,
            @AuthenticationPrincipal Jwt jwt) {
        service.memberAction(id, user(jwt), target, REMOVE);
    }

    @PostMapping("/{id}/members/{target}/ban")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ban(@PathVariable long id,
            @PathVariable long target,
            @AuthenticationPrincipal Jwt jwt) {
        service.memberAction(id, user(jwt), target, BAN);
    }

    @PostMapping("/{id}/members/{target}/unban")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unban(@PathVariable long id,
            @PathVariable long target,
            @AuthenticationPrincipal Jwt jwt) {
        service.memberAction(id, user(jwt), target, UNBAN);
    }

    @PostMapping("/{id}/invites")
    @ResponseStatus(HttpStatus.CREATED)
    public ClassroomInvite invite(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ClassroomInviteRequest input) {
        return service.invite(id, user(jwt), input);
    }

    @GetMapping("/{id}/invites")
    public Page<ClassroomInvite> invites(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        return service.invites(id, user(jwt), pagination(page, size));
    }

    @GetMapping("/me/invites")
    public Page<ClassroomInvite> inbox(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        return service.inbox(user(jwt), pagination(page, size));
    }

    @DeleteMapping("/{id}/invites/{key}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable long id,
            @PathVariable long key,
            @AuthenticationPrincipal Jwt jwt) {
        service.revoke(id, user(jwt), key);
    }

    @PostMapping("/preview-by-code")
    public Classroom preview(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody InviteCodeRequest input) {
        return service.preview(input.code(), user(jwt));
    }

    @PostMapping("/join-by-code")
    public AdmissionResponse redeem(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody InviteCodeRequest input) {
        return service.redeem(input.code(), user(jwt));
    }

    @PostMapping("/{id}/join")
    public AdmissionResponse join(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt) {
        return service.join(id, user(jwt));
    }

    @GetMapping("/{id}/join-requests")
    public Page<JoinRequestResponse> requests(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        return service.requests(id, user(jwt), pagination(page, size));
    }

    @PostMapping("/{id}/join-requests/{request}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approve(@PathVariable long id,
            @PathVariable long request,
            @AuthenticationPrincipal Jwt jwt) {
        service.decide(id, user(jwt), request, true);
    }

    @PostMapping("/{id}/join-requests/{request}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@PathVariable long id,
            @PathVariable long request,
            @AuthenticationPrincipal Jwt jwt) {
        service.decide(id, user(jwt), request, false);
    }

    @GetMapping("/{id}/audit-logs")
    public Page<ClassroomAuditResponse> events(@PathVariable long id,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        return service.events(id, user(jwt), pagination(page, size));
    }
}
