package com.codeforge.backend.submission.controller;

import com.codeforge.backend.submission.dto.BulkRejudgeRequest;
import com.codeforge.backend.submission.dto.BulkRejudgeResult;
import com.codeforge.backend.problem.dto.RunCodeRequest;
import com.codeforge.backend.problem.dto.RunCodeResponse;
import com.codeforge.backend.common.pagination.PaginationValidator;
import com.codeforge.backend.submission.dto.ClassSubmissionRequest;
import com.codeforge.backend.submission.dto.ClassSubmissionSummary;
import com.codeforge.backend.submission.dto.SubmissionResponse;
import com.codeforge.backend.submission.service.ClassSubmissionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ClassSubmissionController {
    private final ClassSubmissionService service;

    ClassSubmissionController(ClassSubmissionService service) {
        this.service = service;
    }

    @PostMapping("/assignments/{assignmentId}/problems/{problemId}/run")
    public RunCodeResponse run(@PathVariable long assignmentId, @PathVariable long problemId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody RunCodeRequest input) {
        return service.run(assignmentId, problemId, Long.parseLong(jwt.getSubject()), input);
    }

    @PostMapping("/assignments/{assignmentId}/problems/{problemId}/submissions")
    @ResponseStatus(HttpStatus.CREATED)
    public SubmissionResponse create(@PathVariable long assignmentId, @PathVariable long problemId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ClassSubmissionRequest input) {
        return service.create(assignmentId, problemId, Long.parseLong(jwt.getSubject()), input);
    }

    @GetMapping("/classrooms/{classroomId}/submissions")
    public Page<ClassSubmissionSummary> history(@PathVariable long classroomId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Long assignmentId, @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long problemId, @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        PaginationValidator.validate(page, size, 100);
        var pageable = PageRequest.of(page == null ? 0 : Integer.parseInt(page),
                size == null ? 20 : Integer.parseInt(size));
        if (pageable.getOffset() > Integer.MAX_VALUE) throw new IllegalArgumentException("CODE_INVALID_PAGE_PARAMETER");
        return service.history(classroomId, assignmentId, Long.parseLong(jwt.getSubject()), userId, problemId, pageable);
    }

    @PostMapping("/classrooms/{classroomId}/submissions/rejudge")
    public BulkRejudgeResult bulk(@PathVariable long classroomId, @AuthenticationPrincipal Jwt jwt,
                                  @Valid @RequestBody BulkRejudgeRequest request) {
        return service.bulk(classroomId, Long.parseLong(jwt.getSubject()), request);
    }

    @PostMapping("/classrooms/{classroomId}/submissions/{id}/rejudge")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rejudge(@PathVariable long classroomId, @PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        service.rejudge(classroomId, id, Long.parseLong(jwt.getSubject()));
    }

    @GetMapping("/classrooms/{classroomId}/submissions/{id}")
    public SubmissionResponse detail(@PathVariable long classroomId, @PathVariable long id,
            @AuthenticationPrincipal Jwt jwt) {
        return service.detail(classroomId, id, Long.parseLong(jwt.getSubject()));
    }
}
