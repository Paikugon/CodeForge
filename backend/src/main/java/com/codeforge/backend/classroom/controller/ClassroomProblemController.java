package com.codeforge.backend.classroom.controller;

import com.codeforge.backend.common.pagination.PaginationValidator;
import com.codeforge.backend.problem.dto.ProblemListResponse;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.service.ProblemService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/classrooms/{classroomId}/problems")
public class ClassroomProblemController {
    private final ProblemService problems;

    public ClassroomProblemController(ProblemService problems) {
        this.problems = problems;
    }

    @GetMapping
    public Page<ProblemListResponse> list(@PathVariable long classroomId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ProblemStatus status,
            @RequestParam(required = false) String page, @RequestParam(required = false) String size,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        PaginationValidator.validate(page, size, 100);
        return problems.classroomProblems(classroomId, Long.parseLong(jwt.getSubject()), status, pageable);
    }
}
