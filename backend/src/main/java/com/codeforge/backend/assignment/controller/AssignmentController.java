package com.codeforge.backend.assignment.controller;

import com.codeforge.backend.assignment.dto.AssignmentListResponse;
import com.codeforge.backend.assignment.dto.AssignmentRequest;
import com.codeforge.backend.assignment.dto.AssignmentResponse;
import com.codeforge.backend.assignment.service.AssignmentService;
import com.codeforge.backend.common.pagination.PaginationValidator;
import com.codeforge.backend.problem.dto.ProblemResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AssignmentController {
    private final AssignmentService service;

    AssignmentController(AssignmentService service) {
        this.service = service;
    }

    private long user(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }

    @GetMapping("/classrooms/{classroomId}/assignments")
    public Page<AssignmentListResponse> list(@PathVariable long classroomId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page, @RequestParam(required = false) String size) {
        PaginationValidator.validate(page, size, 100);
        var pageable = PageRequest.of(page == null ? 0 : Integer.parseInt(page),
                size == null ? 20 : Integer.parseInt(size));
        if (pageable.getOffset() > Integer.MAX_VALUE) throw new IllegalArgumentException("CODE_INVALID_PAGE_PARAMETER");
        return service.list(classroomId, user(jwt), pageable);
    }

    @PostMapping("/classrooms/{classroomId}/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentResponse create(@PathVariable long classroomId, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AssignmentRequest input) {
        return service.create(classroomId, user(jwt), input);
    }

    @GetMapping("/assignments/{id}")
    public AssignmentResponse detail(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return service.detail(id, user(jwt));
    }

    @GetMapping("/assignments/{id}/problems/{problemId}")
    public ProblemResponse problem(@PathVariable long id, @PathVariable long problemId, @AuthenticationPrincipal Jwt jwt) {
        return service.problem(id, problemId, user(jwt));
    }

    @PutMapping("/assignments/{id}")
    public AssignmentResponse update(@PathVariable long id, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AssignmentRequest input) {
        return service.update(id, user(jwt), input);
    }

    @PostMapping("/assignments/{id}/publish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void publish(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        service.publish(id, user(jwt));
    }

    @PostMapping("/assignments/{id}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        service.close(id, user(jwt));
    }

    public record ReopenRequest(@NotNull OffsetDateTime deadline) {}

    @PostMapping("/assignments/{id}/reopen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reopen(@PathVariable long id, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody(required = false) ReopenRequest request) {
        service.reopen(id, user(jwt), request == null ? null : request.deadline());
    }

    @PostMapping("/assignments/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        service.archive(id, user(jwt));
    }

    @DeleteMapping("/assignments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, user(jwt));
    }
}
