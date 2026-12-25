package com.codeforge.backend.assignment.service;

import com.codeforge.backend.assignment.dto.*;
import com.codeforge.backend.assignment.model.Assignment;
import com.codeforge.backend.assignment.repository.GradeRepository;
import com.codeforge.backend.classroom.repository.ClassroomRepository;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static com.codeforge.backend.assignment.enums.AssignmentStatus.*;
import static com.codeforge.backend.assignment.service.AssignmentAccessService.missing;
import static org.springframework.http.HttpStatus.FORBIDDEN;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AssignmentGradingService {
    private final AssignmentAccessService access;
    private final GradeRepository grades;
    private final ClassroomRepository classrooms;

    AssignmentGradingService(AssignmentAccessService access, GradeRepository grades, ClassroomRepository classrooms) {
        this.access = access;
        this.grades = grades;
        this.classrooms = classrooms;
    }

    private static ResponseStatusException denied() {
        return new ResponseStatusException(FORBIDDEN, "CODE_GRADES_FORBIDDEN");
    }

    private Assignment staffAssignment(long id, long user) {
        var view = access.view(id, user, OffsetDateTime.now());
        if (!view.staff()) throw denied();
        return view.assignment();
    }

    public AssignmentGrade progress(long id, long user) {
        var view = access.view(id, user, OffsetDateTime.now());
        if (!view.showContent()) throw missing();
        if (view.staff()) throw denied();
        var roster = grades.students(view.assignment().getClassroomId(), id, user, Pageable.unpaged()).getContent();
        if (roster.isEmpty()) throw missing();
        return new Gradebook(grades, List.of(id), roster).grade(id, roster.getFirst());
    }

    private Page<AssignmentGrade> rows(Assignment a, Pageable pageable) {
        var roster = grades.students(a.getClassroomId(), a.getId(), null, pageable);
        var book = new Gradebook(grades, List.of(a.getId()), roster.getContent());
        return roster.map(student -> book.grade(a.getId(), student));
    }

    public Page<AssignmentGrade> grades(long id, long user, Pageable pageable) {
        var assignment = staffAssignment(id, user);
        return pageable.isUnpaged() ? rows(assignment, pageable) : rankedGrades(assignment, pageable);
    }

    public AssignmentStatistics statistics(long id, long user) {
        var a = staffAssignment(id, user);
        var roster = grades.students(a.getClassroomId(), id, null, Pageable.unpaged()).getContent();
        var book = new Gradebook(grades, List.of(id), roster);
        return book.statistics(id, roster.stream().map(student -> book.grade(id, student)).toList());
    }

    public Page<LeaderboardEntry> leaderboard(long id, long user, Pageable pageable) {
        var now = OffsetDateTime.now();
        var view = access.view(id, user, now);
        var a = view.assignment();
        var status = a.statusAt(now);
        if (!view.showContent() || status == DRAFT || status == SCHEDULED) throw missing();
        var room = classrooms.findById(a.getClassroomId()).orElseThrow(AssignmentAccessService::missing);
        boolean visible = switch (room.getLeaderboard()) {
            case DISABLED -> false;
            case ALWAYS -> true;
            case AFTER_DEADLINE -> a.getDueAt() != null ? !now.isBefore(a.getDueAt())
                    : status == CLOSED || status == ARCHIVED;
        };
        if (!visible) throw denied();

        return rankedGrades(a, pageable).map(row -> new LeaderboardEntry(row.rank(), row.userId(),
                row.username(), row.points(), row.maxPoints(), row.solved()));
    }

    private Page<AssignmentGrade> rankedGrades(Assignment a, Pageable pageable) {
        var ranked = rows(a, Pageable.unpaged()).stream()
                .sorted(Comparator.comparingLong((AssignmentGrade grade) -> grade.points()).reversed()
                        .thenComparingLong(grade -> grade.userId())).toList();
        List<AssignmentGrade> entries = new ArrayList<>();
        int rank = 0;
        for (int i = 0; i < ranked.size(); i++) {
            var row = ranked.get(i);
            if (i == 0 || row.points() != ranked.get(i - 1).points()) rank = i + 1;
            if (i >= pageable.getOffset() && entries.size() < pageable.getPageSize()) {
                entries.add(row.withRank(rank));
            }
        }
        return new PageImpl<>(entries, pageable, ranked.size());
    }

    private Page<ClassroomGrade> classroomRows(long room, List<Assignment> assignments, Pageable pageable) {
        var roster = grades.students(room, null, null, pageable);
        var book = new Gradebook(grades, assignments.stream().map(assignment -> assignment.getId()).toList(), roster.getContent());
        return roster.map(student -> book.classroomGrade(assignments, student));
    }

    public Page<ClassroomGrade> classroomGrades(long room, long user, Pageable pageable) {
        if (!access.staff(room, user)) throw denied();
        return classroomRows(room, grades.started(room, OffsetDateTime.now()), pageable);
    }

    public ClassroomStatistics classroomStatistics(long room, long user) {
        if (!access.staff(room, user)) throw denied();
        var assignments = grades.started(room, OffsetDateTime.now());
        var rows = classroomRows(room, assignments, Pageable.unpaged());
        long assigned = 0, completed = 0, missing = 0, submissions = 0;
        for (var row : rows) {
            assigned += row.assigned();
            completed += row.completed();
            missing += row.assignments().stream().filter(score -> score.submissions() == 0).count();
            submissions += row.submissions();
        }
        return new ClassroomStatistics(room, rows.getTotalElements(), assignments.size(), assigned, completed,
                missing, submissions, Gradebook.percentage(completed, assigned));
    }
}
