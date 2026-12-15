package com.codeforge.backend.assignment.repository;

import com.codeforge.backend.assignment.dto.AssignmentProblemResponse;
import com.codeforge.backend.assignment.model.AssignmentProblem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AssignmentProblemRepository extends JpaRepository<AssignmentProblem, Long> {
    @Modifying
    @Query("""
            delete from AssignmentProblem link where link.problemId = :problemId
            and not exists (select 1 from Submission s where s.assignmentProblemId = link.id)
            and link.assignmentId in (
                select a.id from Assignment a join Classroom c on c.id = a.classroomId
                where c.status = DELETED
            )
            """)
    void detachFromDeletedClassrooms(long problemId);

    boolean existsByProblemId(long problemId);
    Optional<AssignmentProblem> findByAssignmentIdAndProblemId(long assignmentId, long problemId);
    boolean existsByAssignmentIdAndProblemId(long assignmentId, long problemId);
    List<AssignmentProblem> findByAssignmentIdOrderByOrderIndex(long assignmentId);
    void deleteByAssignmentId(long assignmentId);

    @Query("""
            select new com.codeforge.backend.assignment.dto.AssignmentProblemResponse(
                link.id, p.id, p.title, link.orderIndex, link.points)
            from AssignmentProblem link join Problem p on p.id = link.problemId
            where link.assignmentId = :id order by link.orderIndex
            """)
    List<AssignmentProblemResponse> summaries(long id);
}
