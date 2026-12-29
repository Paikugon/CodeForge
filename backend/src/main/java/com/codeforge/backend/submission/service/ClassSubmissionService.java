package com.codeforge.backend.submission.service;

import com.codeforge.backend.submission.dto.BulkRejudgeRequest;
import com.codeforge.backend.submission.dto.BulkRejudgeResult;
import com.codeforge.backend.problem.service.RunCodeService;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.assignment.model.Assignment;
import com.codeforge.backend.assignment.model.AssignmentProblem;
import com.codeforge.backend.problem.dto.RunCodeRequest;
import com.codeforge.backend.problem.dto.RunCodeResponse;
import com.codeforge.backend.assignment.enums.AssignmentStatus;
import com.codeforge.backend.assignment.repository.AssignmentProblemRepository;
import com.codeforge.backend.assignment.repository.AssignmentRepository;
import com.codeforge.backend.assignment.service.AssignmentAccessService;
import com.codeforge.backend.classroom.service.ClassroomAccessService;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.submission.dto.ClassSubmissionRequest;
import com.codeforge.backend.submission.dto.ClassSubmissionSummary;
import com.codeforge.backend.submission.dto.SubmissionResponse;
import com.codeforge.backend.submission.enums.SubmissionLanguage;
import com.codeforge.backend.submission.model.Submission;
import com.codeforge.backend.submission.repository.SubmissionRepository;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import static com.codeforge.backend.common.error.ErrorCode.SUBMISSION_NOT_FOUND;
import static org.springframework.http.HttpStatus.*;

@Service
public class ClassSubmissionService {
    private final RunCodeService runner;
    private final SubmissionRepository submissions;
    private final SubmissionService responses;
    private final ClassroomAccessService classrooms;
    private final AssignmentAccessService access;
    private final AssignmentRepository assignments;
    private final AssignmentProblemRepository links;
    private final ProblemRepository problems;
    private final TransactionTemplate transaction;

    ClassSubmissionService(RunCodeService runner, SubmissionRepository submissions, SubmissionService responses,
            ClassroomAccessService classrooms, AssignmentAccessService access,
            AssignmentRepository assignments, AssignmentProblemRepository links,
            ProblemRepository problems, PlatformTransactionManager manager) {
        this.runner = runner;
        this.submissions = submissions;
        this.responses = responses;
        this.classrooms = classrooms;
        this.access = access;
        this.assignments = assignments;
        this.links = links;
        this.problems = problems;
        this.transaction = new TransactionTemplate(manager);
    }

    public SubmissionResponse create(long assignmentId, long problemId, long user, ClassSubmissionRequest input) {
        // Commit the reserved attempt before the queue worker reads it on another connection.
        Submission saved = transaction.execute(status -> reserve(assignmentId, problemId, user, input));
        return responses.toResponse(Objects.requireNonNull(saved), SubmissionVisibilityPolicy.Viewer.OWNER);
    }

    private record Target(Assignment assignment, AssignmentProblem link, Problem problem, boolean late) {}

    public RunCodeResponse run(long assignmentId, long problemId, long user, RunCodeRequest input) {
        // Release the classroom lock before waiting for the judge.
        Problem problem = transaction.execute(status ->
                target(assignmentId, problemId, user, input.language()).problem());
        return runner.runAuthorized(Objects.requireNonNull(problem), input);
    }

    private Target target(long assignmentId, long problemId, long user, String requestedLanguage) {
        long room = assignments.findClassroomId(assignmentId).orElseThrow(ClassSubmissionService::missing);
        classrooms.active(room);
        var now = OffsetDateTime.now();
        var view = access.view(assignmentId, user, now);
        if (view.staff()) throw new ResponseStatusException(FORBIDDEN, "CODE_ASSIGNMENT_STUDENT_REQUIRED");
        var assignment = view.assignment();
        var state = assignment.statusAt(now);
        if (state != AssignmentStatus.OPEN && state != AssignmentStatus.LATE) {
            throw new ResponseStatusException(CONFLICT, "CODE_ASSIGNMENT_NOT_OPEN");
        }
        var link = links.findByAssignmentIdAndProblemId(assignmentId, problemId)
                .orElseThrow(ClassSubmissionService::missing);
        var problem = problems.findById(problemId)
                .filter(p -> p.availableForAssignment(room))
                .orElseThrow(ClassSubmissionService::missing);
        SubmissionService.requireReady(problem, requestedLanguage);
        var language = SubmissionLanguage.valueOf(requestedLanguage.toUpperCase(Locale.ROOT));
        if (!assignment.getLanguages().isEmpty() && !assignment.getLanguages().contains(language)) {
            throw new ResponseStatusException(BAD_REQUEST, "CODE_ASSIGNMENT_LANGUAGE_NOT_ALLOWED");
        }
        return new Target(assignment, link, problem, state == AssignmentStatus.LATE);
    }

    private Submission reserve(long assignmentId, long problemId, long user, ClassSubmissionRequest input) {
        var target = target(assignmentId, problemId, user, input.language());
        var assignment = target.assignment();
        var link = target.link();
        if (assignment.getMaxAttempts() != null
                && submissions.usedAttempts(link.getId(), user) >= assignment.getMaxAttempts()) {
            throw new ResponseStatusException(CONFLICT, "CODE_ASSIGNMENT_ATTEMPTS_EXHAUSTED");
        }
        int number = Math.toIntExact(submissions.countByAssignmentProblemIdAndUserId(link.getId(), user) + 1);
        Submission submission = new Submission(problemId, user, input.language(), input.sourceCode());
        submission.assign(link.getId(), target.late(), number);
        return submissions.saveAndFlush(submission);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Page<ClassSubmissionSummary> history(long room, Long assignmentId, long user,
            Long studentId, Long problemId, Pageable pageable) {
        boolean staff = access.staff(room, user);
        return submissions.classHistory(room, assignmentId, staff ? studentId : Long.valueOf(user), problemId, pageable);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SubmissionResponse detail(long room, long id, long user) {
        boolean staff = access.staff(room, user);
        var submission = submissions.classDetail(room, null, staff ? null : user, id)
                .orElseThrow(ClassSubmissionService::missing);
        return responses.toResponse(submission, staff ? SubmissionVisibilityPolicy.Viewer.CLASS_STAFF
                : SubmissionVisibilityPolicy.Viewer.OWNER);
    }

    @Transactional
    public void rejudge(long room, long id, long user) {
        access.requireManager(room, user);
        responses.requeue(submissions.lockAssignment(room, id).orElseThrow(ClassSubmissionService::missing));
    }

    @Transactional
    public BulkRejudgeResult bulk(long room, long user, BulkRejudgeRequest request) {
        access.requireManager(room, user);
        return responses.bulk(room, request);
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(NOT_FOUND, SUBMISSION_NOT_FOUND);
    }
}
