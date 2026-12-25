package com.codeforge.backend.problem.service;

import com.codeforge.backend.assignment.repository.AssignmentProblemRepository;
import com.codeforge.backend.classroom.service.ClassroomAccessService;
import com.codeforge.backend.problem.dto.ProblemRequest;
import com.codeforge.backend.problem.dto.ProblemListResponse;
import com.codeforge.backend.problem.dto.ProblemResponse;
import com.codeforge.backend.problem.enums.ProblemDifficulty;
import com.codeforge.backend.problem.enums.ProblemStatus;
import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.repository.ProblemRepository;
import com.codeforge.backend.submission.repository.SubmissionRepository;
import com.codeforge.backend.submission.dto.ProblemSubmissionStats;
import com.codeforge.backend.testcase.dto.TestCaseRequest;
import com.codeforge.backend.testcase.dto.TestCaseResponse;
import com.codeforge.backend.testcase.event.TestCasesChangedEvent;
import com.codeforge.backend.problem.event.ProblemDeletedEvent;
import com.codeforge.backend.testcase.model.TestCase;
import com.codeforge.backend.testcase.repository.TestCaseRepository;
import com.codeforge.backend.testcase.service.TestCaseService;
import com.codeforge.backend.testcase.service.TestCaseSyncService;
import com.codeforge.backend.tag.model.Tag;
import com.codeforge.backend.tag.repository.TagRepository;
import com.codeforge.backend.tag.dto.TagResponse;
import com.codeforge.backend.user.enums.UserRole;
import com.codeforge.backend.user.model.User;
import com.codeforge.backend.user.repository.UserRepository;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.Set;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static com.codeforge.backend.common.error.ErrorCode.PROBLEM_SELF_REVIEW_FORBIDDEN;
import static com.codeforge.backend.common.error.ErrorCode.TAG_NOT_FOUND;
import static com.codeforge.backend.common.error.ErrorCode.TEST_CASE_SYNC_FAILED;
import static com.codeforge.backend.common.error.ErrorCode.USER_NOT_FOUND;

@Service
public class ProblemService {

    private final ProblemRepository problemRepository;
    private final AssignmentProblemRepository assignmentProblems;
    private final ClassroomAccessService classrooms;
    private final TestCaseRepository testCaseRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final SubmissionRepository submissionRepository;
    private final TagRepository tagRepository;
    private final TestCaseService testCaseService;
    private final TestCaseSyncService testCaseSyncService;
    private final UserRepository userRepository;

    public ProblemService(
            ProblemRepository problemRepository,
            AssignmentProblemRepository assignmentProblems,
            ClassroomAccessService classrooms,
            TestCaseRepository testCaseRepository,
            ApplicationEventPublisher eventPublisher,
            SubmissionRepository submissionRepository,
            TagRepository tagRepository,
            TestCaseService testCaseService,
            TestCaseSyncService testCaseSyncService,
            UserRepository userRepository) {
        this.problemRepository = problemRepository;
        this.assignmentProblems = assignmentProblems;
        this.classrooms = classrooms;
        this.testCaseRepository = testCaseRepository;
        this.eventPublisher = eventPublisher;
        this.submissionRepository = submissionRepository;
        this.tagRepository = tagRepository;
        this.testCaseService = testCaseService;
        this.testCaseSyncService = testCaseSyncService;
        this.userRepository = userRepository;
    }

    @Transactional
    public ProblemResponse create(ProblemRequest request) {
        return create(request, null);
    }

    @Transactional
    public ProblemResponse create(ProblemRequest request, Long creatorId) {
        if (problemRepository.existsBySlug(request.slug())) {
            throw new ProblemAlreadyExistsException(request.slug());
        }

        Problem problem = new Problem(
                request.title(),
                request.slug(),
                request.description(),
                request.timeLimitMs() == null ? 1000 : request.timeLimitMs(),
                request.memoryLimitMb() == null ? 256 : request.memoryLimitMb(),
                request.difficulty() == null ? ProblemDifficulty.EASY : request.difficulty());
        if (creatorId != null) {
            User creator = userRepository.findById(creatorId)
                    .orElseThrow(() -> new ProblemNotFoundException(creatorId));
            problem.setCreatedBy(creator);
        }
        if (request.classroomId() != null) {
            if (creatorId == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "CODE_FORBIDDEN");
            classrooms.active(request.classroomId());
            classrooms.manager(request.classroomId(), creatorId);
            problem.assignToClassroom(request.classroomId());
        }
        applySpj(problem, request);
        // problem is drafted by default
        replaceTags(problem, request.tagIds());
        try {
            Problem saved = problemRepository.saveAndFlush(problem);
            List<TestCaseResponse> testCases = request.testCases() == null || request.testCases().isEmpty()
                    ? List.of()
                    : testCaseService.createInitialBatch(saved, request.testCases());
            return ProblemResponse.from(
                    saved,
                    testCases,
                    true);
        } catch (DataIntegrityViolationException ex) {
            if (isSlugConstraintViolation(ex)) {
                throw new ProblemAlreadyExistsException(request.slug());
            }

            throw ex;
        }
    }

    private boolean isSlugConstraintViolation(Throwable exception) {
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof ConstraintViolationException constraintEx
                    && "uk_problems_slug".equals(
                            constraintEx.getConstraintName())) {
                return true;
            }

            cause = cause.getCause();
        }

        return false;
    }

    @Transactional(readOnly = true)
    public Page<ProblemListResponse> findAll(
            Pageable pageable,
            ProblemStatus status,
            ProblemDifficulty difficulty,
            List<Long> tagIds,
            boolean isAdmin) {
        return findSummaries(null, null, isAdmin ? status : ProblemStatus.PUBLISHED, difficulty, tagIds, pageable);
    }

    @Transactional(readOnly = true)
    public Page<ProblemListResponse> findAuthored(
            long authorId, Long classroomId, ProblemStatus status, ProblemDifficulty difficulty, List<Long> tagIds, Pageable pageable) {
        if (classroomId != null) classrooms.manager(classroomId, authorId);
        return findSummaries(authorId, classroomId, status, difficulty, tagIds, pageable);
    }

    @Transactional(readOnly = true)
    public Page<ProblemListResponse> classroomProblems(long classroomId, long userId,
            ProblemStatus status, Pageable pageable) {
        classrooms.manager(classroomId, userId);
        return findSummaries(null, classroomId, status, null, null, pageable);
    }

    private Page<ProblemListResponse> findSummaries(
            Long authorId, Long classroomId, ProblemStatus status, ProblemDifficulty difficulty, List<Long> tagIds, Pageable pageable) {
        List<Long> normalizedTagIds = normalizeTagIds(tagIds);
        return withSubmissionStats(
                problemRepository.findAllSummaries(
                        authorId,
                        classroomId,
                        status,
                        difficulty,
                        normalizedTagIds,
                        normalizedTagIds == null ? 0 : normalizedTagIds.size(),
                        pageable));
    }

    @Transactional(readOnly = true)
    public Page<ProblemListResponse> findAll(Pageable pageable) {
        return findAll(pageable, ProblemStatus.PUBLISHED, null, null, false);
    }

    @Transactional(readOnly = true)
    public Page<ProblemListResponse> findAll(
            Pageable pageable,
            ProblemStatus status,
            boolean isAdmin) {
        return findAll(pageable, status, null, null, isAdmin);
    }

    @Transactional(readOnly = true)
    public Page<ProblemListResponse> findSolvedByUserId(
            long userId,
            Pageable pageable,
            ProblemDifficulty difficulty,
            List<Long> tagIds,
            boolean isAdmin) {
        List<Long> normalizedTagIds = normalizeTagIds(tagIds);
        return withSubmissionStats(
                problemRepository.findSolvedByUserId(
                        userId,
                        ProblemStatus.PUBLISHED,
                        difficulty,
                        normalizedTagIds,
                        normalizedTagIds == null ? 0 : normalizedTagIds.size(),
                        pageable));
    }

    @Transactional(readOnly = true)
    public Page<ProblemListResponse> findSolvedByUserId(long userId, Pageable pageable) {
        return findSolvedByUserId(userId, pageable, null, null, false);
    }

    @Transactional(readOnly = true)
    public Page<ProblemListResponse> findUnsolvedByUserId(
            long userId,
            Pageable pageable,
            ProblemDifficulty difficulty,
            List<Long> tagIds,
            boolean isAdmin) {
        List<Long> normalizedTagIds = normalizeTagIds(tagIds);
        return withSubmissionStats(
                problemRepository.findUnsolvedByUserId(
                        userId,
                        ProblemStatus.PUBLISHED,
                        difficulty,
                        normalizedTagIds,
                        normalizedTagIds == null ? 0 : normalizedTagIds.size(),
                        pageable));
    }

    @Transactional(readOnly = true)
    public Page<ProblemListResponse> findUnsolvedByUserId(long userId, Pageable pageable) {
        return findUnsolvedByUserId(userId, pageable, null, null, false);
    }

    private List<Long> normalizeTagIds(List<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            return null;
        }
        return tagIds.stream().distinct().toList();
    }

    @Transactional(readOnly = true)
    public ProblemResponse authoring(Long id, Long userId, boolean canManageProblems) {
        Problem problem = problemRepository.findById(id).orElseThrow(() -> new ProblemNotFoundException(id));
        if (problem.isClassroomProblem() ? !classrooms.canManage(problem.getClassroomId(), userId)
                : !canManageProblems && !ProblemAccessService.isOwner(problem, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "CODE_FORBIDDEN");
        }
        return ProblemResponse.from(problem, List.of(), true);
    }

    @Transactional(readOnly = true)
    public ProblemResponse findById(
            Long id,
            boolean includeSpecialJudgeDetails,
            boolean isAdmin) {
        return findById(id, includeSpecialJudgeDetails, isAdmin, null);
    }

    @Transactional(readOnly = true)
    public ProblemResponse findById(Long id, boolean includeSpecialJudgeDetails, boolean isAdmin, Long userId) {
        return problemRepository.findById(id)
                .filter(problem -> problem.isClassroomProblem()
                        ? classrooms.canManage(problem.getClassroomId(), userId)
                        : isAdmin || problem.getStatus() == ProblemStatus.PUBLISHED)
                .map(problem -> ProblemResponse.from(
                        problem,
                        testCaseRepository.findSampleByProblemId(problem.getId())
                                .stream()
                                .map(this::toResponse)
                                .toList(),
                        includeSpecialJudgeDetails)
                        .withSubmissionStats(findSubmissionStats(problem.getId())))
                .orElseThrow(() -> new ProblemNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public ProblemResponse findById(Long id, boolean includeSpecialJudgeDetails) {
        return findById(id, includeSpecialJudgeDetails, false);
    }

    private Page<ProblemListResponse> withSubmissionStats(Page<ProblemListResponse> page) {
        if (page.isEmpty()) {
            return page;
        }

        List<Long> problemIds = page.getContent().stream()
                .map(summary -> summary.id())
                .toList();
        Map<Long, List<TagResponse>> tagsByProblemId = problemRepository
                .findAllWithTagsByIdIn(problemIds)
                .stream()
                .collect(Collectors.toMap(
                        problem -> problem.getId(),
                        problem -> problem.getTags().stream().map(TagResponse::from).toList()));
        Map<Long, ProblemSubmissionStats> statsByProblemId = submissionRepository
                .findProblemSubmissionStats(problemIds)
                .stream()
                .collect(Collectors.toMap(stats -> stats.problemId(), Function.identity()));

        return page.map(problem -> problem
                .withTags(tagsByProblemId.getOrDefault(problem.id(), List.of()))
                .withSubmissionStats(statsByProblemId.get(problem.id())));
    }

    private ProblemSubmissionStats findSubmissionStats(Long problemId) {
        return submissionRepository.findProblemSubmissionStats(List.of(problemId))
                .stream()
                .findFirst()
                .orElse(null);
    }

    private TestCaseResponse toResponse(TestCase testCase) {
        return new TestCaseResponse(
                testCase.getId(),
                testCase.getProblemId(),
                testCase.getInput(),
                testCase.getExpectedOutput(),
                testCase.getIsSample(),
                testCase.getOrderIndex(),
                testCase.getCreatedAt(),
                testCase.getUpdatedAt());
    }

    private Problem classroomProblemForUpdate(Long id, long userId) {
        Problem problem = lockForEdit(id, userId);
        if (!problem.isClassroomProblem()) throw new ProblemNotFoundException(id);
        return problem;
    }

    private Problem lockForEdit(Long id, long userId) {
        // Use the same lock order as assignment updates. Classroom ownership is immutable.
        problemRepository.findClassroomId(id).ifPresent(room -> {
            classrooms.active(room);
            classrooms.manager(room, userId);
        });
        return problemRepository.findByIdForTestCaseUpdate(id)
                .orElseThrow(() -> new ProblemNotFoundException(id));
    }

    @Transactional
    public void ready(Long id, long userId) {
        Problem problem = classroomProblemForUpdate(id, userId);
        if (problem.getStatus() != ProblemStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_INVALID_PROBLEM_STATUS");
        }
        if (testCaseRepository.countByProblemId(id) == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CODE_TEST_CASES_REQUIRED");
        }
        syncForPublication(id);
        problem.setStatus(ProblemStatus.READY);
    }

    private void requireUnusedByAssignments(Long id) {
        assignmentProblems.detachFromDeletedClassrooms(id);
        if (assignmentProblems.existsByProblemId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_PROBLEM_IN_ASSIGNMENT");
        }
    }

    @Transactional
    public void reopenDraft(Long id, long userId) {
        Problem problem = classroomProblemForUpdate(id, userId);
        if (problem.getStatus() != ProblemStatus.READY) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_INVALID_PROBLEM_STATUS");
        }
        requireUnusedByAssignments(id);
        problem.setStatus(ProblemStatus.DRAFT);
    }

    @Transactional
    public ProblemResponse copyForReview(Long id, long userId, String slug) {
        Problem source = classroomProblemForUpdate(id, userId);
        if (source.getStatus() != ProblemStatus.READY) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_INVALID_PROBLEM_STATUS");
        }
        if (problemRepository.existsBySlug(slug)) throw new ProblemAlreadyExistsException(slug);
        Problem draft = new Problem(source.getTitle(), slug, source.getDescription(),
                source.getTimeLimitMs(), source.getMemoryLimitMb(), source.getDifficulty());
        draft.setCreatedBy(source.getCreatedBy());
        copyEditableFields(source, draft);
        problemRepository.saveAndFlush(draft);
        copyTestCases(testCaseRepository.findByProblemIdOrderByOrderIndexAscIdAsc(id), draft.getId());
        return ProblemResponse.from(draft, List.of(), true);
    }

    @Transactional
    public ProblemResponse createRevision(Long id, Long authorId) {
        Problem published = problemRepository.findByIdForTestCaseUpdate(id)
                .orElseThrow(() -> new ProblemNotFoundException(id));
        if (!ProblemAccessService.isOwner(published, authorId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "CODE_FORBIDDEN");
        }
        if (published.getStatus() != ProblemStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_INVALID_PROBLEM_STATUS");
        }

        var existing = problemRepository.findByRevisionOf(id);
        if (existing.isPresent()) {
            return ProblemResponse.from(existing.get(), List.of(), true);
        }

        Problem revision = new Problem(published.getTitle(), "~revision-" + id, published.getDescription(),
                published.getTimeLimitMs(), published.getMemoryLimitMb(), published.getDifficulty());
        revision.setRevisionOf(id);
        revision.setProposedSlug(published.getSlug());
        revision.setCreatedBy(published.getCreatedBy());
        copyEditableFields(published, revision);
        problemRepository.saveAndFlush(revision);
        copyTestCases(testCaseRepository.findByProblemIdOrderByOrderIndexAscIdAsc(id), revision.getId());
        return ProblemResponse.from(revision, List.of(), true);
    }

    @Transactional
    public void delete(Long id, long userId, boolean manager) {
        Problem problem = lockForEdit(id, userId);
        if (!problem.isClassroomProblem() && !manager) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "CODE_FORBIDDEN");
        }
        if (problemRepository.findByRevisionOf(id).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_PROBLEM_HAS_OPEN_REVISION");
        }
        requireUnusedByAssignments(id);
        if (submissionRepository.existsByProblemId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    com.codeforge.backend.common.error.ErrorCode.PROBLEM_HAS_SUBMISSIONS);
        }

        problemRepository.delete(problem);
        // event to remove test cases from storage after commit. The listener will
        // handle the deletion of the test case directory.
        eventPublisher.publishEvent(new ProblemDeletedEvent(id));
    }

    @Transactional
    public ProblemResponse edit(Long id, ProblemRequest request, Long userId, boolean canManageProblems) {
        if (request.testCases() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    com.codeforge.backend.common.error.ErrorCode.TEST_CASES_CREATE_ONLY);
        }
        Problem problem = lockForEdit(id, userId);
        if (!problem.isClassroomProblem()) {
            requireCanEdit(problem, userId, canManageProblems);
        }
        if (request.classroomId() != null && !request.classroomId().equals(problem.getClassroomId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_PROBLEM_CLASSROOM_IMMUTABLE");
        }
        ProblemAccessService.requireEditableVersion(problem);

        if (problem.getRevisionOf() != null) {
            if (problemRepository.existsBySlugAndIdNot(request.slug(), problem.getRevisionOf())) {
                throw new ProblemAlreadyExistsException(request.slug());
            }
            problem.setProposedSlug(request.slug());
        } else if (request.slug() != null && !request.slug().equals(problem.getSlug())) {
            if (problemRepository.existsBySlug(request.slug())) {
                throw new ProblemAlreadyExistsException(request.slug());
            }
            problem.setSlug(request.slug());
        }
        if (request.title() != null && request.title().length() > 0 && !request.title().equals(problem.getTitle())) {
            problem.setTitle(request.title());
        }
        if (request.description() != null && request.description().length() > 0
                && !request.description().equals(problem.getDescription())) {
            problem.setDescription(request.description());
        }
        if (request.timeLimitMs() != null && !request.timeLimitMs().equals(problem.getTimeLimitMs())) {
            problem.setTimeLimitMs(request.timeLimitMs());
        }
        if (request.memoryLimitMb() != null && !request.memoryLimitMb().equals(problem.getMemoryLimitMb())) {
            problem.setMemoryLimitMb(request.memoryLimitMb());
        }
        if (request.difficulty() != null && !request.difficulty().equals(problem.getDifficulty())) {
            problem.setDifficulty(request.difficulty());
        }
        boolean spjChanged = (request.spjEnabled() != null || request.spjSource() != null)
                && applySpj(problem, request);
        if (request.tagIds() != null) {
            replaceTags(problem, request.tagIds());
        }

        try {
            if (spjChanged) {
                problem.markTestCasesPending();
                eventPublisher.publishEvent(new TestCasesChangedEvent(problem.getId()));
            }
            return ProblemResponse.from(
                    problemRepository.saveAndFlush(problem),
                    List.of(),
                    true)
                    .withSubmissionStats(findSubmissionStats(problem.getId()));
        } catch (DataIntegrityViolationException exception) {
            if (isSlugConstraintViolation(exception)) {
                throw new ProblemAlreadyExistsException(request.slug());
            }
            throw exception;
        }
    }

    private boolean applySpj(Problem problem, ProblemRequest request) {
        boolean enabled = request.spjEnabled() != null
                ? request.spjEnabled()
                : problem.isSpjEnabled();

        String source = request.spjSource() != null
                ? request.spjSource()
                : problem.getSpjSource();

        if (!enabled) {
            source = null;
        } else if (source == null || source.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "CODE_SPJ_SOURCE_REQUIRED");
        }

        boolean changed = enabled != problem.isSpjEnabled() || !Objects.equals(source, problem.getSpjSource());
        problem.setSpjEnabled(enabled);
        problem.setSpjSource(source);
        return changed;
    }

    private void replaceTags(Problem problem, Set<Long> tagIds) {
        Set<Long> requestedIds = tagIds == null ? Set.of() : new LinkedHashSet<>(tagIds);
        List<Tag> tags = tagRepository.findAllById(requestedIds);
        if (tags.size() != requestedIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, TAG_NOT_FOUND);
        }
        problem.getTags().clear();
        problem.getTags().addAll(tags);
    }

    @Transactional
    public void submitForReview(Long id, Long creatorId) {
        Problem problem = problemRepository.findByIdForTestCaseUpdate(id)
                .orElseThrow(() -> new ProblemNotFoundException(id));

        if (problem.getCreatedBy() == null
                || !creatorId.equals(problem.getCreatedBy().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "CODE_FORBIDDEN");
        }

        if (problem.isClassroomProblem() || problem.getStatus() != ProblemStatus.DRAFT
                && problem.getStatus() != ProblemStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_INVALID_PROBLEM_STATUS");
        }

        if (testCaseRepository.countByProblemId(id) == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CODE_TEST_CASES_REQUIRED");
        }

        problem.setStatus(ProblemStatus.PENDING_REVIEW);
        problem.setReviewToken(UUID.randomUUID());
        problem.setReviewedBy(null);
        problem.setReviewedAt(null);
        problem.setReviewNote(null);
    }

    @Transactional
    public void withdrawReview(Long id, Long authorId, UUID expectedReviewToken) {
        Problem problem = problemRepository.findByIdForTestCaseUpdate(id)
                .orElseThrow(() -> new ProblemNotFoundException(id));
        if (!ProblemAccessService.isOwner(problem, authorId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "CODE_FORBIDDEN");
        }
        requirePendingReview(problem);
        requireReviewVersion(problem, expectedReviewToken);
        problem.setStatus(ProblemStatus.DRAFT);
        problem.setReviewToken(null);
    }

    @Transactional
    public void approve(Long id, Long reviewerId, UUID expectedReviewToken) {
        Long parentId = problemRepository.findRevisionParentId(id).orElse(null);
        Problem published = parentId == null ? null : problemRepository.findByIdForTestCaseUpdate(parentId)
                .orElseThrow(() -> new ProblemNotFoundException(parentId));
        Problem problem = problemRepository.findByIdForTestCaseUpdate(id)
                .orElseThrow(() -> new ProblemNotFoundException(id));

        if (problem.isClassroomProblem()) throw new ProblemNotFoundException(id);
        User reviewer = requireReviewPermission(problem, reviewerId);
        boolean adminPublishingOwnDraft = published == null && reviewer.getRole() == UserRole.ADMIN
                && problem.getStatus() == ProblemStatus.DRAFT
                && ProblemAccessService.isOwner(problem, reviewerId);
        if (!adminPublishingOwnDraft) {
            requirePendingReview(problem);
        }
        requireReviewVersion(problem, expectedReviewToken);

        if (testCaseRepository.countByProblemId(id) == 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "CODE_TEST_CASES_REQUIRED");
        }

        if (published != null) {
            publishRevision(problem, published, reviewer);
            return;
        }
        syncForPublication(problem.getId());
        markPublished(problem, reviewer);
    }

    private void publishRevision(Problem revision, Problem published, User reviewer) {
        if (published.getStatus() != ProblemStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_INVALID_PROBLEM_STATUS");
        }
        String slug = revision.getProposedSlug();
        if (problemRepository.existsBySlugAndIdNot(slug, published.getId())) {
            throw new ProblemAlreadyExistsException(slug);
        }

        var proposedCases = testCaseRepository.findByProblemIdOrderByOrderIndexAscIdAsc(revision.getId());
        var activeCases = testCaseRepository.findByProblemIdOrderByOrderIndexAscIdAsc(published.getId());
        var proposedInputs = proposedCases.stream().map(this::caseContent).toList();
        boolean casesChanged = !proposedInputs.equals(activeCases.stream().map(this::caseContent).toList());
        boolean spjChanged = published.isSpjEnabled() != revision.isSpjEnabled()
                || !Objects.equals(published.getSpjSource(), revision.getSpjSource());

        published.setSlug(slug);
        copyEditableFields(revision, published);
        try {
            problemRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            if (isSlugConstraintViolation(exception)) {
                throw new ProblemAlreadyExistsException(slug);
            }
            throw exception;
        }
        if (casesChanged) {
            testCaseRepository.deleteAllForProblem(published.getId());
            copyTestCases(proposedCases, published.getId());
        }
        if (casesChanged || spjChanged || !published.isTestCasesSynced()) {
            syncForPublication(published.getId());
        }
        markPublished(published, reviewer);
        testCaseRepository.deleteAllForProblem(revision.getId());
        problemRepository.delete(revision);
    }

    private void copyEditableFields(Problem source, Problem target) {
        target.setTitle(source.getTitle());
        target.setDescription(source.getDescription());
        target.setDifficulty(source.getDifficulty());
        target.setTimeLimitMs(source.getTimeLimitMs());
        target.setMemoryLimitMb(source.getMemoryLimitMb());
        target.setSpjEnabled(source.isSpjEnabled());
        target.setSpjSource(source.getSpjSource());
        target.getTags().clear();
        target.getTags().addAll(source.getTags());
    }

    private void copyTestCases(List<TestCase> cases, Long problemId) {
        testCaseRepository.saveAll(cases.stream()
                .map(testCase -> new TestCase(problemId, testCase.getInput(), testCase.getExpectedOutput(),
                        testCase.getIsSample(), testCase.getOrderIndex()))
                .toList());
    }

    private TestCaseRequest caseContent(TestCase testCase) {
        return new TestCaseRequest(testCase.getInput(), testCase.getExpectedOutput(),
                testCase.getIsSample(), testCase.getOrderIndex());
    }

    private void syncForPublication(Long id) {
        try {
            testCaseSyncService.syncProblem(id);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, TEST_CASE_SYNC_FAILED, exception);
        }
    }

    private void markPublished(Problem problem, User reviewer) {
        problem.setStatus(ProblemStatus.PUBLISHED);
        problem.setReviewToken(null);
        problem.setReviewedBy(reviewer);
        problem.setReviewedAt(OffsetDateTime.now(ZoneOffset.UTC));
        problem.setReviewNote(null);
    }

    @Transactional
    public void reject(Long id, Long reviewerId, String reviewNote, UUID expectedReviewToken) {
        Problem problem = problemRepository.findByIdForTestCaseUpdate(id)
                .orElseThrow(() -> new ProblemNotFoundException(id));

        if (problem.isClassroomProblem()) throw new ProblemNotFoundException(id);
        User reviewer = requireReviewPermission(problem, reviewerId);
        requirePendingReview(problem);
        requireReviewVersion(problem, expectedReviewToken);

        problem.setStatus(ProblemStatus.REJECTED);
        problem.setReviewToken(null);
        problem.setReviewedBy(reviewer);
        problem.setReviewedAt(OffsetDateTime.now(ZoneOffset.UTC));
        problem.setReviewNote(reviewNote.strip());
    }

    private User requireReviewPermission(Problem problem, Long reviewerId) {
        User reviewer = userRepository.findById(reviewerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, USER_NOT_FOUND));
        if (reviewer.getRole() != UserRole.ADMIN && ProblemAccessService.isOwner(problem, reviewerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, PROBLEM_SELF_REVIEW_FORBIDDEN);
        }
        return reviewer;
    }

    private void requireReviewVersion(Problem problem, UUID expectedReviewToken) {
        if (expectedReviewToken != null && !expectedReviewToken.equals(problem.getReviewToken())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CODE_PROBLEM_REVIEW_VERSION_CHANGED");
        }
    }

    private void requirePendingReview(Problem problem) {
        if (problem.getStatus() != ProblemStatus.PENDING_REVIEW) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "CODE_PROBLEM_NOT_PENDING_REVIEW");
        }
    }

    // helper method to check if the user can edit the problem. Throws a
    // ResponseStatusException if not allowed.
    private void requireCanEdit(Problem problem, Long userId, boolean canManageProblems) {
        if (canManageProblems) {
            return;
        }

        boolean isOwner = ProblemAccessService.isOwner(problem, userId);
        boolean isEditable = problem.getStatus() == ProblemStatus.DRAFT
                || problem.getStatus() == ProblemStatus.REJECTED;

        if (!isOwner || !isEditable) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "CODE_FORBIDDEN");
        }
    }
}
