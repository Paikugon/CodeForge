package com.codeforge.backend.contest;

import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.submission.dto.*;
import com.codeforge.backend.submission.model.Submission;
import com.codeforge.backend.submission.repository.SubmissionRepository;
import com.codeforge.backend.submission.service.SubmissionService;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
@Transactional(readOnly = true)
class ContestService {
    record Create(@NotBlank @Size(max = 160) String title, @NotNull OffsetDateTime startsAt,
                  @NotNull OffsetDateTime endsAt,
                  @NotNull @Size(min = 1, max = 26) List<@NotNull @Positive Long> problemIds) {}
    record Task(long id, String title) {}
    record Summary(long id, String title, OffsetDateTime startsAt, OffsetDateTime endsAt, String phase) {}
    record Detail(Summary contest, OffsetDateTime serverTime, boolean registered, List<Task> problems,
                  List<ContestBoard.Row> standings) {}

    private final ContestRepository contests;
    private final ContestBoard board;
    private final ProblemRepository problems;
    private final SubmissionRepository submissions;
    private final SubmissionService judge;

    ContestService(ContestRepository contests, ContestBoard board, ProblemRepository problems,
                   SubmissionRepository submissions, SubmissionService judge) {
        this.contests = contests;
        this.board = board;
        this.problems = problems;
        this.submissions = submissions;
        this.judge = judge;
    }

    private static Summary summary(Contest c, OffsetDateTime now) {
        return new Summary(c.id, c.title, c.startsAt, c.endsAt, c.phase(now));
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(NOT_FOUND, "CODE_CONTEST_NOT_FOUND");
    }

    private Contest find(long id) {
        return contests.findById(id).orElseThrow(ContestService::missing);
    }

    private Problem published(long id) {
        return problems.findById(id).filter(p -> !p.isClassroomProblem() && p.getRevisionOf() == null
                && p.getStatus() == ProblemStatus.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "CODE_PROBLEM_NOT_FOUND"));
    }

    Page<Summary> list(int page) {
        var now = OffsetDateTime.now();
        return contests.findAll(PageRequest.of(page, 20, Sort.Direction.DESC, "startsAt", "id"))
                .map(c -> summary(c, now));
    }

    @Transactional
    Summary create(Create input, long user) {
        var now = OffsetDateTime.now();
        if (!input.endsAt().isAfter(input.startsAt()) || !input.endsAt().isAfter(now)
                || new HashSet<>(input.problemIds()).size() != input.problemIds().size())
            throw new ResponseStatusException(BAD_REQUEST, "CODE_INVALID_CONTEST");
        var c = new Contest();
        c.title = input.title().strip();
        c.creatorId = user;
        c.startsAt = input.startsAt();
        c.endsAt = input.endsAt();
        for (long id : input.problemIds()) {
            SubmissionService.requireTests(published(id));
            c.problems.add(id);
        }
        return summary(contests.save(c), now);
    }

    Detail detail(long id, long user, boolean standings) {
        var c = find(id);
        var now = OffsetDateTime.now();
        List<Task> tasks = new ArrayList<>();
        if (!now.isBefore(c.startsAt)) {
            var titles = new HashMap<Long, String>();
            for (var p : problems.findAllById(c.problems))
                if (p.getStatus() == ProblemStatus.PUBLISHED) titles.put(p.getId(), p.getTitle());
            for (long pid : c.problems) tasks.add(new Task(pid, titles.get(pid)));
        }
        return new Detail(summary(c, now), now, contests.registered(id, user), tasks,
                standings ? board.standings(c) : List.of());
    }

    @Transactional
    void register(long id, long user) {
        var c = contests.lockForRegistration(id).orElseThrow(ContestService::missing);
        if (!OffsetDateTime.now().isBefore(c.endsAt))
            throw new ResponseStatusException(CONFLICT, "CODE_CONTEST_ENDED");
        c.participants.add(user);
    }

    @Transactional
    SubmissionResponse submit(long id, long problem, long user, ClassSubmissionRequest input) {
        var c = find(id);
        if (!contests.registered(id, user))
            throw new ResponseStatusException(FORBIDDEN, "CODE_CONTEST_REGISTRATION_REQUIRED");
        if (!"RUNNING".equals(c.phase(OffsetDateTime.now())))
            throw new ResponseStatusException(CONFLICT, "CODE_CONTEST_NOT_RUNNING");
        if (!c.problems.contains(problem)) throw missing();
        SubmissionService.requireReady(published(problem), input.language());
        var submission = new Submission(problem, user, input.language(), input.sourceCode());
        submission.enterContest(id);
        return judge.ownerResponse(submissions.saveAndFlush(submission));
    }

    Page<SubmissionResponse> history(long id, long problem, long user, int page) {
        return submissions.findByContestIdAndUserIdAndProblemIdOrderByIdDesc(id, user, problem,
                PageRequest.of(page, 15)).map(judge::ownerResponse);
    }

    SubmissionResponse submission(long id, long user, long submission) {
        return judge.ownerResponse(submissions.findByContestIdAndUserIdAndId(id, user, submission)
                .orElseThrow(ContestService::missing));
    }

    @Transactional
    BulkRejudgeResult rejudge(long id, long problem) {
        if (!find(id).problems.contains(problem)) throw missing();
        return judge.rejudgeContest(id, problem);
    }
}
