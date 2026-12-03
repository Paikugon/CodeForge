package com.codeforge.backend.problem.service;

import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.repository.ProblemRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("problemAccess")
public class ProblemAccessService {

    private final ProblemRepository problemRepository;

    public ProblemAccessService(ProblemRepository problemRepository) {
        this.problemRepository = problemRepository;
    }

    @Transactional(readOnly = true)
    public boolean canEditDraft(Long problemId, Authentication authentication) {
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

        return problemRepository.findById(problemId)
                .map(problem -> {
                    boolean isOwner = problem.getCreatedBy() != null
                            && userId.equals(problem.getCreatedBy().getId());
                    boolean isEditable = problem.getStatus() == ProblemStatus.DRAFT
                            || problem.getStatus() == ProblemStatus.REJECTED;
                    return isOwner && isEditable;
                })
                .orElse(false);
    }
}