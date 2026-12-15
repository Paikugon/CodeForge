package com.codeforge.backend.submission.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import com.codeforge.backend.submission.dto.ClassSubmissionSummary;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.codeforge.backend.submission.dto.SubmissionListResponse;
import com.codeforge.backend.submission.dto.ProblemSubmissionStats;
import com.codeforge.backend.submission.enums.SubmissionStatus;
import com.codeforge.backend.submission.enums.SubmissionVerdict;
import com.codeforge.backend.submission.model.Submission;

public interface SubmissionRepository
        extends JpaRepository<Submission, Long> {

    // Assignments using a catalog problem count in stats, but only direct practice appears in public feeds.
    String STATS_SCOPE = """
            from Submission s join Problem p on p.id = s.problemId
            where p.classroomId is null and p.status = PUBLISHED and p.revisionOf is null
            """;


    @Query("select s " + STATS_SCOPE + " and s.id = :id and (s.assignmentProblemId is null or s.userId = :viewer)")
    Optional<Submission> findVisibleById(long id, long viewer);

    boolean existsByProblemId(long problemId);

    @Query("""
            select new com.codeforge.backend.submission.dto.SubmissionListResponse(
                s.id, s.userId, u.username, s.problemId, p.slug,
                concat(p.slug, ' - ', p.title), s.language, s.status, s.verdict,
                s.executionTimeMs, s.memoryUsedKb, s.passedTestCases,
                s.totalTestCases, s.createdAt, s.updatedAt)
            from Submission s
            left join User u on u.id = s.userId
            join Problem p on p.id = s.problemId
            where ((:personal = true and s.userId = :userId) or s.assignmentProblemId is null) and p.classroomId is null
              and p.status = PUBLISHED and p.revisionOf is null
              and (:userId is null or s.userId = :userId)
              and (:problemId is null or s.problemId = :problemId)
              and (:verdict is null or s.verdict = :verdict)
            """)
    Page<SubmissionListResponse> findSummaries(boolean personal, Long userId, Long problemId,
                                                      SubmissionVerdict verdict, Pageable pageable);

    @Query("""
            select count(s) > 0 from Submission s join AssignmentProblem link on link.id = s.assignmentProblemId
            where link.assignmentId = :id
            """)
    boolean hasSubmissions(long id);

    @Query("""
            select count(s) from Submission s where s.assignmentProblemId = :linkId and s.userId = :userId
            and s.status <> FAILED and (s.verdict is null or s.verdict <> SE)
            """)
    long usedAttempts(long linkId, long userId);

    long countByAssignmentProblemIdAndUserId(long linkId, long userId);

    String CLASS_SCOPE = """
            from Submission s join AssignmentProblem link on link.id = s.assignmentProblemId
            join Assignment a on a.id = link.assignmentId
            join User u on u.id = s.userId
            where a.classroomId = :classroomId
              and (:assignmentId is null or a.id = :assignmentId)
              and (:userId is null or s.userId = :userId)
            """;

    @Query("""
            select new com.codeforge.backend.submission.dto.ClassSubmissionSummary(
                s.id, a.id, s.assignmentProblemId, s.problemId, s.userId, u.username,
                s.language, s.status, s.verdict, s.late, s.attemptNumber, s.createdAt)
            """ + CLASS_SCOPE + """
            and (:problemId is null or s.problemId = :problemId)
            order by s.id desc
            """)
    Page<ClassSubmissionSummary> classHistory(
            long classroomId, Long assignmentId, Long userId, Long problemId, Pageable pageable);

    @Query("select s " + CLASS_SCOPE + " and s.id = :id")
    Optional<Submission> classDetail(long classroomId, Long assignmentId, Long userId, long id);

    @Query("""
            select new com.codeforge.backend.submission.dto.ProblemSubmissionStats(
                s.problemId,
                count(s),
                sum(case when s.verdict = com.codeforge.backend.submission.enums.SubmissionVerdict.AC
                         then 1 else 0 end))
            from Submission s
            join Problem p on p.id = s.problemId
            where p.classroomId is null and s.problemId in :problemIds
              and (s.assignmentProblemId is null or (p.status = PUBLISHED and p.revisionOf is null))
              and s.status = com.codeforge.backend.submission.enums.SubmissionStatus.COMPLETED
              and s.verdict in (
                  com.codeforge.backend.submission.enums.SubmissionVerdict.AC,
                  com.codeforge.backend.submission.enums.SubmissionVerdict.WA,
                  com.codeforge.backend.submission.enums.SubmissionVerdict.TLE,
                  com.codeforge.backend.submission.enums.SubmissionVerdict.MLE,
                  com.codeforge.backend.submission.enums.SubmissionVerdict.RE,
                  com.codeforge.backend.submission.enums.SubmissionVerdict.CE)
            group by s.problemId
            """)
    List<ProblemSubmissionStats> findProblemSubmissionStats(
            @Param("problemIds") Collection<Long> problemIds);

    @Query("select count(s) " + STATS_SCOPE + " and s.userId = :userId")
    long countByUserId(Long userId);

    @Query("select count(s) " + STATS_SCOPE + " and s.userId = :userId and s.verdict = AC")
    long countAcceptedByUserId(Long userId);

    @Query("select count(distinct s.problemId) " + STATS_SCOPE + " and s.userId = :userId and s.verdict = AC")
    long countSolvedProblemsByUserId(Long userId);

    @Query("select count(distinct s.problemId) " + STATS_SCOPE + """
            and s.userId = :userId and s.verdict is not null
            and not exists (
                select 1 from Submission s2 where s2.problemId = s.problemId
                and s2.userId = :userId and s2.verdict = AC
            )
            """)
    long countUnsolvedProblemsByUserId(Long userId);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Submission s
            set s.status = :failedStatus,
                s.errorMessage = :errorMessage,
                s.updatedAt = :updatedAt
            where s.status in :unfinishedStatuses
            """)
    int failUnfinishedSubmissions(
            @Param("unfinishedStatuses") Collection<SubmissionStatus> unfinishedStatuses,
            @Param("failedStatus") SubmissionStatus failedStatus,
            @Param("errorMessage") String errorMessage,
            @Param("updatedAt") OffsetDateTime updatedAt);

    // check if any submission exists with the given testCaseDirectoryId and judging
    boolean existsByTestCaseDirectoryIdAndStatusNot(
        String testCaseDirectoryId,
        SubmissionStatus status);
}
