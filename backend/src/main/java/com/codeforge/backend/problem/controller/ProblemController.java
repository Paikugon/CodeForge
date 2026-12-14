package com.codeforge.backend.problem.controller;

import com.codeforge.backend.common.pagination.PaginationValidator;
import com.codeforge.backend.problem.dto.ProblemRequest;
import com.codeforge.backend.problem.dto.ProblemListResponse;
import com.codeforge.backend.problem.dto.ProblemResponse;
import com.codeforge.backend.problem.dto.ProblemReviewRequest;
import com.codeforge.backend.problem.dto.RunCodeRequest;
import com.codeforge.backend.problem.dto.RunCodeResponse;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.enums.ProblemVisibility;
import com.codeforge.backend.problem.dto.PublicDraftRequest;
import com.codeforge.backend.problem.service.ProblemService;
import com.codeforge.backend.problem.service.RunCodeService;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import com.codeforge.backend.problem.enums.ProblemDifficulty;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/problems")
public class ProblemController {

    private final ProblemService problemService;
    private final RunCodeService runCodeService;

    public ProblemController(ProblemService problemService, RunCodeService runCodeService) {
        this.problemService = problemService;
        this.runCodeService = runCodeService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()") // any authenticated user can create a DRAFT problem
    public ProblemResponse create(
            @Valid @RequestBody ProblemRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return problemService.create(request, Long.parseLong(jwt.getSubject()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("isAuthenticated()")
    public void delete(@PathVariable Long id, Authentication authentication) {
        problemService.delete(id, Long.parseLong(authentication.getName()), canManageProblems(authentication));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("isAuthenticated()")
    public ProblemResponse edit(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody ProblemRequest request) {
        Long userId = Long.parseLong(authentication.getName());
        boolean canManageProblems = canManageProblems(authentication);
        return problemService.edit(id, request, userId, canManageProblems);
    }

    @GetMapping
    public Page<ProblemListResponse> findAll(
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) ProblemStatus status,
            @RequestParam(required = false) List<Long> tagIds,
            @RequestParam(required = false) ProblemDifficulty difficulty,
            Authentication authentication,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        PaginationValidator.validate(page, size, 100);

        return problemService.findAll(pageable, status, difficulty, tagIds, canManageProblems(authentication));
    }

    @GetMapping("/{id}")
    public ProblemResponse findById(
            @PathVariable Long id,
            Authentication authentication, @AuthenticationPrincipal Jwt jwt) {
        boolean canManageProblems = canManageProblems(authentication);
        return problemService.findById(id, canManageProblems, canManageProblems,
                jwt == null ? null : Long.parseLong(jwt.getSubject()));
    }

    @GetMapping("/me/authored")
    public Page<ProblemListResponse> findAuthoredByCurrentUser(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ProblemVisibility visibility,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) ProblemStatus status,
            @RequestParam(required = false) List<Long> tagIds,
            @RequestParam(required = false) ProblemDifficulty difficulty,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        PaginationValidator.validate(page, size, 100);
        return problemService.findAuthored(Long.parseLong(jwt.getSubject()), visibility, status, difficulty, tagIds, pageable);
    }

    @GetMapping("/me/solved")
    public Page<ProblemListResponse> findSolvedByCurrentUser(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) List<Long> tagIds,
            @RequestParam(required = false) ProblemDifficulty difficulty,
            Authentication authentication,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        PaginationValidator.validate(page, size, 100);
        return problemService.findSolvedByUserId(
                Long.parseLong(jwt.getSubject()), pageable, difficulty, tagIds, canManageProblems(authentication));
    }

    @GetMapping("/me/unsolved")
    public Page<ProblemListResponse> findUnsolvedByCurrentUser(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) List<Long> tagIds,
            @RequestParam(required = false) ProblemDifficulty difficulty,
            Authentication authentication,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        PaginationValidator.validate(page, size, 100);
        return problemService.findUnsolvedByUserId(
                Long.parseLong(jwt.getSubject()), pageable, difficulty, tagIds, canManageProblems(authentication));
    }

    @GetMapping("/{userId}/solved")
    public Page<ProblemListResponse> findSolvedByUser(
            @PathVariable Long userId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) List<Long> tagIds,
            @RequestParam(required = false) ProblemDifficulty difficulty,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        PaginationValidator.validate(page, size, 100);
        return problemService.findSolvedByUserId(userId, pageable, difficulty, tagIds, false);
    }

    @GetMapping("/{userId}/unsolved")
    public Page<ProblemListResponse> findUnsolvedByUser(
            @PathVariable Long userId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) List<Long> tagIds,
            @RequestParam(required = false) ProblemDifficulty difficulty,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        PaginationValidator.validate(page, size, 100);
        return problemService.findUnsolvedByUserId(userId, pageable, difficulty, tagIds, false);
    }

    @GetMapping("/{id}/authoring")
    @PreAuthorize("isAuthenticated()")
    public ProblemResponse authoring(
            @PathVariable Long id,
            Authentication authentication) {
        return problemService.authoring(id, Long.parseLong(authentication.getName()),
                canManageProblems(authentication));
    }

    @PostMapping("/{id}/run")
    public ResponseEntity<RunCodeResponse> run(
            @PathVariable Long id,
            @Valid @RequestBody RunCodeRequest request,
            Authentication authentication, @AuthenticationPrincipal Jwt jwt) {

        return ResponseEntity.ok(
                runCodeService.run(id, request, canManageProblems(authentication),
                        jwt == null ? null : Long.parseLong(jwt.getSubject())));
    }

    private boolean canManageProblems(Authentication authentication) {
        return authentication != null
                && authentication.getAuthorities().stream()
                        .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())
                                || "ROLE_PROBLEM_MANAGER".equals(authority.getAuthority()));
    }

    @PostMapping("/{id}/ready")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("isAuthenticated()")
    public void ready(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        problemService.ready(id, Long.parseLong(jwt.getSubject()));
    }

    @PostMapping("/{id}/reopen-draft")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("isAuthenticated()")
    public void reopenDraft(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        problemService.reopenDraft(id, Long.parseLong(jwt.getSubject()));
    }

    @PostMapping("/{id}/public-draft")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    public ProblemResponse publicDraft(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt,
                                       @Valid @RequestBody PublicDraftRequest request) {
        return problemService.copyForReview(id, Long.parseLong(jwt.getSubject()), request.slug());
    }

    @PostMapping("/{id}/revisions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    public ProblemResponse createRevision(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return problemService.createRevision(id, Long.parseLong(jwt.getSubject()));
    }

    @PostMapping("/{id}/submit-review")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void submitForReview(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        problemService.submitForReview(id, Long.parseLong(jwt.getSubject()));
    }

    @PostMapping("/{id}/withdraw-review")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("isAuthenticated()")
    public void withdrawReview(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) UUID expectedReviewToken) {
        problemService.withdrawReview(id, Long.parseLong(jwt.getSubject()), expectedReviewToken);
    }

    @PostMapping("/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN', 'PROBLEM_MANAGER')")
    public void approve(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) UUID expectedReviewToken) {
        problemService.approve(id, Long.parseLong(jwt.getSubject()), expectedReviewToken);
    }

    @PostMapping("/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN', 'PROBLEM_MANAGER')")
    public void reject(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ProblemReviewRequest request,
            @RequestParam(required = false) UUID expectedReviewToken) {
        problemService.reject(
                id,
                Long.parseLong(jwt.getSubject()),
                request.reviewNote(), expectedReviewToken);
    }
}
