package com.codeforge.backend.problem.service;

import com.codeforge.backend.judge.dto.RunCodeResult;
import com.codeforge.backend.judge.service.JudgeService;
import com.codeforge.backend.problem.dto.RunCodeRequest;
import com.codeforge.backend.problem.dto.RunCodeResponse;
import com.codeforge.backend.classroom.service.ClassroomAccessService;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import static com.codeforge.backend.common.error.ErrorCode.*;

@Service
public class RunCodeService {

    private final ProblemRepository problemRepository;
    private final JudgeService judgeService;

    private final ClassroomAccessService classrooms;

    public RunCodeService(
            ClassroomAccessService classrooms,
            ProblemRepository problemRepository,
            JudgeService judgeService) {

        this.problemRepository = problemRepository;
        this.classrooms = classrooms;
        this.judgeService = judgeService;
    }

    public RunCodeResponse run(Long problemId, RunCodeRequest request) {
        return run(problemId, request, false);
    }

    public RunCodeResponse run(Long problemId, RunCodeRequest request, boolean isAdmin) {
        return run(problemId, request, isAdmin, null);
    }

    public RunCodeResponse run(Long problemId, RunCodeRequest request, boolean isAdmin, Long userId) {
        Problem problem = problemRepository.findById(problemId)
                .filter(p -> p.isClassroomProblem()
                        ? classrooms.canManage(p.getClassroomId(), userId) && p.getStatus() != ProblemStatus.DISABLED
                        : isAdmin || p.getStatus() == ProblemStatus.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, PROBLEM_NOT_FOUND));

        return runAuthorized(problem, request);
    }

    public RunCodeResponse runAuthorized(Problem problem, RunCodeRequest request) {
        String language = request.language().toLowerCase(java.util.Locale.ROOT);

        if (!language.equals("cpp")
                && !language.equals("java")
                && !language.equals("python")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    UNSUPPORTED_LANGUAGE);
        }

        RunCodeResult result = judgeService.run(
                language,
                request.sourceCode(),
                request.input(),
                problem.getTimeLimitMs(),
                problem.getMemoryLimitMb());

        return new RunCodeResponse(
                result.resultCode(),
                result.stdout(),
                result.exitCode(),
                result.executionTimeMs(),
                result.memoryUsedKb(),
                result.compileOutput());
    }
}