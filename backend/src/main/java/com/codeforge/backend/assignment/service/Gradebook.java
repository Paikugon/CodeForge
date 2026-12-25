package com.codeforge.backend.assignment.service;

import com.codeforge.backend.assignment.dto.*;
import com.codeforge.backend.assignment.dto.AssignmentStatistics.ProblemStatistics;
import com.codeforge.backend.assignment.dto.ClassroomGrade.AssignmentScore;
import com.codeforge.backend.assignment.enums.AssignmentAudience;
import com.codeforge.backend.assignment.model.Assignment;
import com.codeforge.backend.assignment.repository.GradeRepository;
import com.codeforge.backend.assignment.repository.GradeRepository.Item;
import com.codeforge.backend.assignment.repository.GradeRepository.Results;
import com.codeforge.backend.assignment.repository.GradeRepository.Student;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

import static com.codeforge.backend.assignment.enums.ProgressStatus.*;

// One read-only snapshot per request, indexed by assignment problem, never by catalog problem.
final class Gradebook {
    private record Key(long userId, long linkId) {}

    private final Map<Long, List<Item>> items;
    private final Map<Key, Results> results = new HashMap<>();

    Gradebook(GradeRepository repository, Collection<Long> assignments, List<Student> students) {
        items = assignments.isEmpty() ? Map.of() : repository.items(assignments).stream()
                .collect(Collectors.groupingBy(item -> item.getAssignmentId()));
        if (!items.isEmpty() && !students.isEmpty()) {
            var ids = students.stream().map(student -> student.getUserId()).toList();
            for (Results r : repository.results(assignments, ids)) {
                results.put(new Key(r.getUserId(), r.getLinkId()), r);
            }
        }
    }

    private ProblemGrade problem(long userId, Item item) {
        var r = results.get(new Key(userId, item.getLinkId()));
        if (r == null) {
            return new ProblemGrade(item.getLinkId(), item.getProblemId(), item.getTitle(), item.getPoints(),
                    0, NOT_SUBMITTED, 0, 0, 0, 0, 0, 0, false);
        }
        boolean solved = r.getAccepted() > 0;
        long used = r.getUsedAttempts();
        var status = solved ? ACCEPTED : r.getPending() > 0 ? JUDGING : r.getSubmissions() > r.getErrors() ? ATTEMPTED : SYSTEM_ERROR;
        return new ProblemGrade(item.getLinkId(), item.getProblemId(), item.getTitle(), item.getPoints(),
                solved ? item.getPoints() : 0, status, r.getSubmissions(), used, r.getPending(), r.getErrors(),
                r.getAccepted(), r.getLateCount(), solved && r.getOnTimeAc() == 0);
    }

    AssignmentGrade grade(long id, Student student) {
        var grades = items.getOrDefault(id, List.of()).stream().map(i -> problem(student.getUserId(), i)).toList();
        int solved = 0;
        long points = 0, max = 0, submissions = 0;
        for (var grade : grades) {
            if (grade.status() == ACCEPTED) solved++;
            points += grade.points();
            max += grade.maxPoints();
            submissions += grade.submissions();
        }
        return new AssignmentGrade(id, student.getUserId(), student.getUsername(), points, max, solved, grades.size(),
                submissions, !grades.isEmpty() && solved == grades.size(), grades, null);
    }

    ClassroomGrade classroomGrade(List<Assignment> assignments, Student student) {
        List<AssignmentScore> scores = new ArrayList<>();
        int completed = 0;
        long points = 0, max = 0, submissions = 0;
        for (var a : assignments) {
            if (a.getAudience() == AssignmentAudience.SELECTED_MEMBERS
                    && !a.getRecipients().contains(student.getUserId())) continue;
            var grade = grade(a.getId(), student);
            scores.add(new AssignmentScore(a.getId(), a.getTitle(), grade.points(), grade.maxPoints(),
                    grade.completed(), grade.submissions()));
            if (grade.completed()) completed++;
            points += grade.points();
            max += grade.maxPoints();
            submissions += grade.submissions();
        }
        return new ClassroomGrade(student.getUserId(), student.getUsername(), points, max, completed,
                scores.size(), submissions, scores);
    }

    static BigDecimal percentage(long numerator, long denominator) {
        return denominator == 0 ? null : BigDecimal.valueOf(numerator).movePointRight(2)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    AssignmentStatistics statistics(long id, List<AssignmentGrade> grades) {
        List<ProblemStatistics> breakdown = new ArrayList<>();
        var problems = items.getOrDefault(id, List.of());
        for (int index = 0; index < problems.size(); index++) {
            Item item = problems.get(index);
            long solved = 0, missing = 0, total = 0, late = 0, pending = 0, errors = 0, accepted = 0;
            for (var row : grades) {
                var cell = row.problems().get(index);
                if (cell.status() == ACCEPTED) solved++;
                if (cell.status() == NOT_SUBMITTED) missing++;
                total += cell.submissions();
                late += cell.lateSubmissions();
                pending += cell.pending();
                errors += cell.systemErrors();
                accepted += cell.accepted();
            }
            long judged = total - pending - errors;
            breakdown.add(new ProblemStatistics(item.getProblemId(), item.getTitle(), item.getPoints(),
                    solved, missing, total, late, pending, errors, judged, accepted, percentage(accepted, judged)));
        }
        var average = grades.isEmpty() ? null : BigDecimal.valueOf(grades.stream().mapToLong(grade -> grade.points()).sum())
                .divide(BigDecimal.valueOf(grades.size()), 2, RoundingMode.HALF_UP);
        return new AssignmentStatistics(id, grades.size(), grades.stream().filter(grade -> grade.completed()).count(),
                grades.stream().filter(r -> r.submissions() == 0).count(),
                grades.stream().mapToLong(grade -> grade.submissions()).sum(),
                problems.stream().mapToLong(item -> item.getPoints()).sum(), average, breakdown);
    }
}
