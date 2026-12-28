package com.codeforge.backend.assignment.service;

import com.codeforge.backend.assignment.dto.*;
import com.codeforge.backend.assignment.enums.AssignmentAudience;
import com.codeforge.backend.assignment.model.Assignment;
import com.codeforge.backend.assignment.model.AssignmentProblem;
import com.codeforge.backend.assignment.repository.AssignmentProblemRepository;
import com.codeforge.backend.assignment.repository.AssignmentRepository;
import com.codeforge.backend.classroom.repository.ClassroomMemberRepository;
import com.codeforge.backend.problem.dto.ProblemResponse;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.submission.repository.SubmissionRepository;
import com.codeforge.backend.testcase.dto.TestCaseResponse;
import com.codeforge.backend.testcase.repository.TestCaseRepository;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static com.codeforge.backend.assignment.enums.AssignmentStatus.*;
import static com.codeforge.backend.assignment.service.AssignmentAccessService.*;
import static org.springframework.http.HttpStatus.*;

@Service
@Transactional
public class AssignmentService {
    private final SubmissionRepository submissions;
    private final AssignmentRepository assignments;
    private final AssignmentProblemRepository links;
    private final ProblemRepository problems;
    private final TestCaseRepository cases;
    private final ClassroomMemberRepository members;
    private final AssignmentAccessService access;

    AssignmentService(AssignmentRepository assignments, AssignmentProblemRepository links,
                      SubmissionRepository submissions,
                      ProblemRepository problems, TestCaseRepository cases,
                      ClassroomMemberRepository members, AssignmentAccessService access) {
        this.submissions = submissions;
        this.assignments = assignments;
        this.links = links;
        this.problems = problems;
        this.cases = cases;
        this.members = members;
        this.access = access;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Page<AssignmentListResponse> list(long classroomId, long user, Pageable pageable) {
        boolean staff = access.staff(classroomId, user);
        var now = OffsetDateTime.now();
        return assignments.visible(classroomId, staff, user, pageable).map(a -> AssignmentListResponse.from(a, now));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AssignmentResponse detail(long id, long user) {
        var now = OffsetDateTime.now();
        var view = access.view(id, user, now);
        return response(view.assignment(), view.staff(), view.showContent(), now);
    }

    private AssignmentResponse response(Assignment a, boolean staff, boolean show, OffsetDateTime now) {
        var items = show ? links.summaries(a.getId()) : null;
        return new AssignmentResponse(a.getId(), a.getClassroomId(), a.getCreatedBy(), a.getTitle(),
                a.statusAt(now), a.getOpensAt(), a.getDueAt(), a.getClosesAt(), a.isAllowLate(),
                a.getMaxAttempts(), Set.copyOf(a.getLanguages()), staff ? a.getAudience() : null,
                staff ? Set.copyOf(a.getRecipients()) : null, show ? a.getDescription() : null, items,
                items != null ? items.stream().mapToLong(item -> item.points()).sum() : null, now);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProblemResponse problem(long id, long problemId, long user) {
        var view = access.view(id, user, OffsetDateTime.now());
        if (!view.showContent() || !links.existsByAssignmentIdAndProblemId(id, problemId)) throw missing();
        Problem p = problems.findById(problemId).filter(p2 -> p2.availableForAssignment(view.assignment().getClassroomId())).orElseThrow(AssignmentAccessService::missing);
        var samples = cases.findSampleByProblemId(problemId).stream()
                .map(t -> new TestCaseResponse(t.getId(), problemId, t.getInput(), t.getExpectedOutput(),
                        true, t.getOrderIndex(), t.getCreatedAt(), t.getUpdatedAt())).toList();
        return ProblemResponse.from(p, samples, false);
    }

    public AssignmentResponse create(long classroomId, long user, AssignmentRequest input) {
        access.requireManager(classroomId, user);
        validate(classroomId, input);
        checkProblems(input.problems(), classroomId);
        var a = assignments.save(new Assignment(classroomId, user, input));
        insertProblems(a.getId(), input.problems());
        return response(a, true, true, OffsetDateTime.now());
    }

    public AssignmentResponse update(long id, long user, AssignmentRequest input) {
        Assignment a = access.forUpdate(id, user);
        var now = OffsetDateTime.now();
        var status = a.statusAt(now);
        if (status == ARCHIVED) throw conflict();
        validate(a.getClassroomId(), input);
        if (status != DRAFT && input.problems().isEmpty()) throw conflict();
        checkProblems(input.problems(), a.getClassroomId());
        boolean changeProblems = !currentProblems(id).equals(input.problems());
        boolean hasSubmissions = submissions.hasSubmissions(id);
        if (hasSubmissions && (changeProblems || a.getAudience() != input.audience()
                || !a.getRecipients().equals(input.recipientIds()) || !a.getLanguages().equals(input.languages())
                || !Objects.equals(a.getMaxAttempts(), input.maxAttempts())
                || a.isAllowLate() != input.allowLate()
                || !sameInstant(a.getOpensAt(), input.opensAt())
                || !sameInstant(a.getClosesAt(), input.closesAt()))) {
            throw new ResponseStatusException(CONFLICT, "CODE_ASSIGNMENT_HAS_SUBMISSIONS");
        }
        a.update(input);
        // Extending the deadline must not implicitly reopen a finished assignment.
        if (hasSubmissions && status == CLOSED) a.close();
        if (status != DRAFT && status != SCHEDULED && a.getOpensAt() != null && a.getOpensAt().isAfter(now)) {
            throw conflict();
        }
        if (changeProblems) {
            links.deleteByAssignmentId(id);
            links.flush();
            insertProblems(id, input.problems());
        }
        return response(a, true, true, now);
    }

    private static boolean sameInstant(OffsetDateTime current, OffsetDateTime requested) {
        return current == null ? requested == null : requested != null && current.isEqual(requested);
    }

    private void insertProblems(long id, List<AssignmentProblemRequest> items) {
        for (int index = 0; index < items.size(); index++) {
            var item = items.get(index);
            links.save(new AssignmentProblem(id, item.problemId(), index, item.points()));
        }
    }

    private List<AssignmentProblemRequest> currentProblems(long id) {
        return links.findByAssignmentIdOrderByOrderIndex(id).stream()
                .map(item -> new AssignmentProblemRequest(item.getProblemId(), item.getPoints())).toList();
    }

    private void validate(long classroomId, AssignmentRequest input) {
        var start = input.opensAt();
        var due = input.dueAt();
        var end = input.closesAt();
        if ((start != null && due != null && !start.isBefore(due))
                || (start != null && end != null && !start.isBefore(end))
                || (input.allowLate() && (due == null || (end != null && !due.isBefore(end))))
                || (!input.allowLate() && due != null && end != null && !end.isEqual(due))) {
            throw new IllegalArgumentException("CODE_ASSIGNMENT_INVALID_SCHEDULE");
        }
        checkRecipients(classroomId, input.audience(), input.recipientIds());
    }

    private void checkRecipients(long classroomId, AssignmentAudience audience, Set<Long> recipients) {
        boolean selected = audience == AssignmentAudience.SELECTED_MEMBERS;
        if (selected == recipients.isEmpty() || (selected
                && members.countActiveStudents(classroomId, recipients) != recipients.size())) {
            throw new IllegalArgumentException("CODE_ASSIGNMENT_INVALID_RECIPIENTS");
        }
    }

    private void checkProblems(List<AssignmentProblemRequest> items, long classroomId) {
        if (items.isEmpty()) return;
        var ids = items.stream().map(item -> item.problemId()).distinct().sorted().toList();
        if (ids.size() != items.size()) throw new IllegalArgumentException("CODE_ASSIGNMENT_DUPLICATE_PROBLEM");
        var selected = problems.findSelectedForUpdate(ids);
        if (selected.size() != ids.size() || selected.stream().anyMatch(p ->
                !p.availableForAssignment(classroomId))) {
            throw new ResponseStatusException(NOT_FOUND, "CODE_ASSIGNMENT_PROBLEM_UNAVAILABLE");
        }
    }

    public void publish(long id, long user) {
        Assignment a = access.forUpdate(id, user);
        if (a.statusAt(OffsetDateTime.now()) != DRAFT) throw conflict();
        checkRecipients(a.getClassroomId(), a.getAudience(), a.getRecipients());
        var items = currentProblems(id);
        if (items.isEmpty()) throw new IllegalArgumentException("CODE_ASSIGNMENT_PROBLEMS_REQUIRED");
        checkProblems(items, a.getClassroomId());
        var now = OffsetDateTime.now();
        a.publish(now);
        if (a.statusAt(now) == CLOSED) throw new ResponseStatusException(CONFLICT, "CODE_ASSIGNMENT_ALREADY_EXPIRED");
    }

    public void close(long id, long user) {
        Assignment a = access.forUpdate(id, user);
        var state = a.statusAt(OffsetDateTime.now());
        if (state != OPEN && state != LATE) throw conflict();
        a.close();
    }

    public void reopen(long id, long user, OffsetDateTime deadline) {
        Assignment a = access.forUpdate(id, user);
        var now = OffsetDateTime.now();
        if (a.statusAt(now) != CLOSED) throw conflict();
        checkRecipients(a.getClassroomId(), a.getAudience(), a.getRecipients());
        checkProblems(currentProblems(id), a.getClassroomId());
        if (deadline != null) {
            var end = a.getClosesAt() != null ? a.getClosesAt() : a.getDueAt();
            if (!deadline.isAfter(now) || end == null || end.isAfter(now)
                    || (a.isAllowLate() && a.getClosesAt() == null)) {
                throw new IllegalArgumentException("CODE_ASSIGNMENT_INVALID_SCHEDULE");
            }
        }
        a.reopen(deadline);
        if (a.statusAt(now) == CLOSED) throw new ResponseStatusException(CONFLICT, "CODE_ASSIGNMENT_DEADLINE_REQUIRED");
    }

    public void archive(long id, long user) {
        Assignment a = access.forUpdate(id, user);
        if (a.statusAt(OffsetDateTime.now()) != CLOSED) throw conflict();
        a.archive();
    }

    public void delete(long id, long user) {
        Assignment a = access.forUpdate(id, user);
        if (submissions.hasSubmissions(id)) {
            throw new ResponseStatusException(CONFLICT, "CODE_ASSIGNMENT_HAS_SUBMISSIONS");
        }
        links.deleteByAssignmentId(id);
        assignments.delete(a);
    }
}
