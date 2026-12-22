package com.codeforge.backend.problem.repository;

import com.codeforge.backend.problem.model.Problem;
import com.codeforge.backend.problem.dto.ProblemListResponse;
import com.codeforge.backend.problem.enums.ProblemDifficulty;
import com.codeforge.backend.problem.enums.ProblemStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProblemRepository extends JpaRepository<Problem, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Problem p where p.id in :ids order by p.id")
    List<Problem> findSelectedForUpdate(@Param("ids") List<Long> ids);

    @Query("select p.classroomId from Problem p where p.id = :id")
    Optional<Long> findClassroomId(long id);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);

    Optional<Problem> findByRevisionOf(Long problemId);

    @Query("select p.revisionOf from Problem p where p.id = :id")
    Optional<Long> findRevisionParentId(@Param("id") Long id);

    @Query("select p.id from Problem p where p.revisionOf is null and (p.classroomId is null or p.status = READY) order by p.id")
    List<Long> findOriginalProblemIds();

    // Serialize test-case mutations for the same problem while assigning order indexes.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Problem p where p.id = :id")
    Optional<Problem> findByIdForTestCaseUpdate(@Param("id") Long id);

    @Query("""
            select distinct p
            from Problem p
            left join fetch p.tags
            where p.id in :ids
            """)
    List<Problem> findAllWithTagsByIdIn(@Param("ids") Collection<Long> ids);

    @Query("""
            select new com.codeforge.backend.problem.dto.ProblemListResponse(
                p.id, p.title, creator.id, creator.username, coalesce(p.proposedSlug, p.slug), p.timeLimitMs, p.memoryLimitMb,
                p.difficulty, p.status, p.classroomId, p.createdAt, p.updatedAt)
            from Problem p
            left join p.createdBy creator
            where ((:classroomId is null and p.classroomId is null) or p.classroomId = :classroomId)
              and (:authorId is null or creator.id = :authorId)
              and (:status is null or p.status = :status)
              and (:difficulty is null or p.difficulty = :difficulty)
              and (:tagIds is null or (
                  select count(distinct tag.id) from p.tags tag where tag.id in :tagIds
              ) = :tagCount)
            """)
    Page<ProblemListResponse> findAllSummaries(
            @Param("authorId") Long authorId,
            @Param("classroomId") Long classroomId,
            @Param("status") ProblemStatus status,
            @Param("difficulty") ProblemDifficulty difficulty,
            @Param("tagIds") Collection<Long> tagIds,
            @Param("tagCount") long tagCount,
            Pageable pageable);

    @Query(value = """
            select distinct new com.codeforge.backend.problem.dto.ProblemListResponse(
                p.id, p.title, creator.id, creator.username, coalesce(p.proposedSlug, p.slug), p.timeLimitMs, p.memoryLimitMb,
                p.difficulty, p.status, p.classroomId, p.createdAt, p.updatedAt)
            from Problem p
            left join p.createdBy creator
            join com.codeforge.backend.submission.model.Submission s
                on s.problemId = p.id
            where p.classroomId is null and s.context in (PRACTICE, ASSIGNMENT) and s.userId = :userId
              and s.verdict = com.codeforge.backend.submission.enums.SubmissionVerdict.AC
              and (:status is null or p.status = :status)
              and (:difficulty is null or p.difficulty = :difficulty)
              and (:tagIds is null or (
                  select count(distinct tag.id) from p.tags tag where tag.id in :tagIds
              ) = :tagCount)
            """, countQuery = """
            select count(distinct p.id)
            from Problem p
            join com.codeforge.backend.submission.model.Submission s
                on s.problemId = p.id
            where p.classroomId is null and s.context in (PRACTICE, ASSIGNMENT) and s.userId = :userId
              and s.verdict = com.codeforge.backend.submission.enums.SubmissionVerdict.AC
              and (:status is null or p.status = :status)
              and (:difficulty is null or p.difficulty = :difficulty)
              and (:tagIds is null or (
                  select count(distinct tag.id) from p.tags tag where tag.id in :tagIds
              ) = :tagCount)
            """)
    Page<ProblemListResponse> findSolvedByUserId(
            @Param("userId") Long userId,
            @Param("status") ProblemStatus status,
            @Param("difficulty") ProblemDifficulty difficulty,
            @Param("tagIds") Collection<Long> tagIds,
            @Param("tagCount") long tagCount,
            Pageable pageable);

    @Query(value = """
            select new com.codeforge.backend.problem.dto.ProblemListResponse(
                p.id, p.title, creator.id, creator.username, coalesce(p.proposedSlug, p.slug), p.timeLimitMs, p.memoryLimitMb,
                p.difficulty, p.status, p.classroomId, p.createdAt, p.updatedAt)
            from Problem p
            left join p.createdBy creator
            where p.classroomId is null and exists (
                select 1
                from Submission s
                where s.problemId = p.id
                  and s.context in (PRACTICE, ASSIGNMENT) and s.userId = :userId
                  and s.verdict is not null
            )
            and not exists (
                select 1
                from Submission s
                where s.problemId = p.id
                  and s.context in (PRACTICE, ASSIGNMENT) and s.userId = :userId
                  and s.verdict = com.codeforge.backend.submission.enums.SubmissionVerdict.AC
            )
            and (:status is null or p.status = :status)
            and (:difficulty is null or p.difficulty = :difficulty)
            and (:tagIds is null or (
                select count(distinct tag.id) from p.tags tag where tag.id in :tagIds
            ) = :tagCount)
            """, countQuery = """
            select count(p.id)
            from Problem p
            where p.classroomId is null and exists (
                select 1
                from Submission s
                where s.problemId = p.id
                  and s.context in (PRACTICE, ASSIGNMENT) and s.userId = :userId
                  and s.verdict is not null
            )
            and not exists (
                select 1
                from Submission s
                where s.problemId = p.id
                  and s.context in (PRACTICE, ASSIGNMENT) and s.userId = :userId
                  and s.verdict = com.codeforge.backend.submission.enums.SubmissionVerdict.AC
            )
            and (:status is null or p.status = :status)
            and (:difficulty is null or p.difficulty = :difficulty)
            and (:tagIds is null or (
                select count(distinct tag.id) from p.tags tag where tag.id in :tagIds
            ) = :tagCount)
            """)
    Page<ProblemListResponse> findUnsolvedByUserId(
            @Param("userId") Long userId,
            @Param("status") ProblemStatus status,
            @Param("difficulty") ProblemDifficulty difficulty,
            @Param("tagIds") Collection<Long> tagIds,
            @Param("tagCount") long tagCount,
            Pageable pageable);
}
