package com.codeforge.backend.assignment.controller;

import com.codeforge.backend.assignment.dto.*;
import com.codeforge.backend.assignment.service.AssignmentGradingService;
import com.codeforge.backend.common.pagination.PaginationValidator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AssignmentGradingController {
    private final AssignmentGradingService service;

    AssignmentGradingController(AssignmentGradingService service) {
        this.service = service;
    }

    private long user(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }

    private Pageable pagination(String page, String size) {
        PaginationValidator.validate(page, size, 100);
        var result = PageRequest.of(page == null ? 0 : Integer.parseInt(page), size == null ? 20 : Integer.parseInt(size));
        if (result.getOffset() > Integer.MAX_VALUE) throw new IllegalArgumentException("CODE_INVALID_PAGE_PARAMETER");
        return result;
    }

    @GetMapping("/assignments/{id}/progress/me")
    public AssignmentGrade progress(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return service.progress(id, user(jwt));
    }

    @GetMapping("/assignments/{id}/grades")
    public Page<AssignmentGrade> grades(@PathVariable long id, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page, @RequestParam(required = false) String size) {
        return service.grades(id, user(jwt), pagination(page, size));
    }

    @GetMapping("/assignments/{id}/statistics")
    public AssignmentStatistics statistics(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return service.statistics(id, user(jwt));
    }

    @GetMapping("/assignments/{id}/leaderboard")
    public Page<LeaderboardEntry> leaderboard(@PathVariable long id, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page, @RequestParam(required = false) String size) {
        return service.leaderboard(id, user(jwt), pagination(page, size));
    }

    @GetMapping("/classrooms/{id}/grades")
    public Page<ClassroomGrade> classroomGrades(@PathVariable long id, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String page, @RequestParam(required = false) String size) {
        return service.classroomGrades(id, user(jwt), pagination(page, size));
    }

    @GetMapping("/classrooms/{id}/statistics")
    public ClassroomStatistics classroomStatistics(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return service.classroomStatistics(id, user(jwt));
    }

    @GetMapping(value = "/assignments/{id}/grades.csv", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<String> export(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        var rows = service.grades(id, user(jwt), Pageable.unpaged()).getContent();
        var csv = new StringBuilder("\uFEFFuserId,username,points,maxPoints,solved,problemCount,submissions");
        if (!rows.isEmpty()) {
            for (var problem : rows.getFirst().problems()) csv.append(",problem_").append(problem.problemId());
        }
        csv.append("\r\n");
        for (var row : rows) {
            csv.append(row.userId()).append(',').append(csvText(row.username())).append(',')
                    .append(row.points()).append(',').append(row.maxPoints()).append(',').append(row.solved())
                    .append(',').append(row.problemCount()).append(',').append(row.submissions());
            for (var problem : row.problems()) csv.append(',').append(problem.points());
            csv.append("\r\n");
        }
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=assignment-" + id + "-grades.csv").body(csv.toString());
    }

    private String csvText(String value) {
        String stripped = value.stripLeading();
        if (!stripped.isEmpty() && "=+-@".indexOf(stripped.charAt(0)) >= 0) value = "'" + value;
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
