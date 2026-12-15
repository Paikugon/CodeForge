package com.codeforge.backend.problem.service;

import com.codeforge.backend.classroom.service.ClassroomAccessService;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service("problemAccess")
public class ProblemAccessService {

    private final ProblemRepository problemRepository;

    private final ClassroomAccessService classrooms;

    public ProblemAccessService(ProblemRepository problemRepository, ClassroomAccessService classrooms) {
        this.classrooms = classrooms;
        this.problemRepository = problemRepository;
    }

    @Transactional(readOnly = true)
    public boolean canEditDraft(Long problemId, Authentication authentication) {
        return problemRepository.findById(problemId)
                .map(problem -> !problem.isClassroomProblem() && canEditOwnedDraft(problem, authentication))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean canAddTestCases(Long problemId, Authentication authentication) {
        return problemRepository.findById(problemId)
                .map(problem -> !problem.isClassroomProblem() && canAddOwnedTestCases(problem, authentication))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean canReadSyncStatus(Long problemId, Authentication authentication) {
        return problemRepository.findById(problemId)
                .map(problem -> !problem.isClassroomProblem() && isOwner(problem, authentication))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean canManageTestCases(Long id, Authentication authentication) {
        return problemRepository.findById(id)
                .map(p -> p.isClassroomProblem()
                        ? classrooms.canManage(p.getClassroomId(), Long.valueOf(authentication.getName()))
                        : canManageProblems(authentication))
                .orElseGet(() -> canManageProblems(authentication));
    }

    @Transactional(readOnly = true)
    public boolean canReadTestCases(Long id, Authentication authentication) {
        return problemRepository.findById(id)
                .map(problem -> !problem.isClassroomProblem() && canEditOwnedDraft(problem, authentication))
                .orElse(false);
    }

    public static boolean canManageProblems(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())
                        || "ROLE_PROBLEM_MANAGER".equals(authority.getAuthority()));
    }

    public static boolean canEditOwnedDraft(Problem problem, Authentication authentication) {
        return isOwner(problem, authentication)
                && (problem.getStatus() == ProblemStatus.DRAFT || problem.getStatus() == ProblemStatus.REJECTED);
    }

    public static boolean canAddOwnedTestCases(Problem problem, Authentication authentication) {
        return canEditOwnedDraft(problem, authentication)
                || (problem.getStatus() == ProblemStatus.PUBLISHED && isOwner(problem, authentication));
    }

    public static void requireEditableVersion(Problem problem) {
        if (problem.isClassroomProblem() && problem.getStatus() != ProblemStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_INVALID_PROBLEM_STATUS");
        }
        if (problem.getStatus() == ProblemStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_PROBLEM_REVISION_REQUIRED");
        }
        if (problem.getRevisionOf() != null && problem.getStatus() == ProblemStatus.PENDING_REVIEW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_INVALID_PROBLEM_STATUS");
        }
    }

    public static boolean isOwner(Problem problem, Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            return false;
        }

        final Long userId;
        try {
            userId = Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException exception) {
            return false;
        }

        return isOwner(problem, userId);
    }

    public static boolean isOwner(Problem problem, Long userId) {
        return userId != null && problem.getCreatedBy() != null && userId.equals(problem.getCreatedBy().getId());
    }
}