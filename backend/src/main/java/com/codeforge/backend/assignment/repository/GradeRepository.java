package com.codeforge.backend.assignment.repository;

import com.codeforge.backend.assignment.model.Assignment;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface GradeRepository extends Repository<Assignment, Long> {
    interface Student {
        long getUserId();
        String getUsername();
    }

    // Filter before paging so excluded students cannot affect the page totals.
    @Query("""
            select m.userId as userId, u.username as username
            from ClassroomMember m join User u on u.id = m.userId
            where m.classroomId = :room and m.state = 'ACTIVE' and m.role = STUDENT
              and (:student is null or m.userId = :student)
              and (:assignment is null or exists (
                  select 1 from Assignment a where a.id = :assignment and a.classroomId = m.classroomId
                  and (a.audience = ALL_MEMBERS or m.userId member of a.recipients)))
            order by m.userId
            """)
    Page<Student> students(long room, Long assignment, Long student, Pageable pageable);

    // Load the recipient sets in the same query for the classroom gradebook.
    @Query("""
            select distinct a from Assignment a left join fetch a.recipients
            where a.classroomId = :room and a.publishedAt is not null
              and (a.opensAt is null or a.opensAt <= :now)
            order by a.id
            """)
    List<Assignment> started(long room, OffsetDateTime now);

    interface Item {
        long getAssignmentId();
        long getLinkId();
        long getProblemId();
        String getTitle();
        int getPoints();
    }

    @Query("""
            select link.assignmentId as assignmentId, link.id as linkId,
                   p.id as problemId, p.title as title, link.points as points
            from AssignmentProblem link join Problem p on p.id = link.problemId
            where link.assignmentId in :assignments
            order by link.assignmentId, link.orderIndex
            """)
    List<Item> items(Collection<Long> assignments);

    interface Results {
        long getUserId();
        long getLinkId();
        long getSubmissions();
        long getPending();
        long getErrors();
        long getUsedAttempts();
        long getAccepted();
        long getOnTimeAc();
        long getLateCount();
    }

    // Only grouped counts leave the database. No source code or hidden testcase data is loaded.
    @Query("""
            select s.userId as userId, link.id as linkId, count(s) as submissions,
                sum(case when s.originalAttemptCharged = true or (s.originalAttemptCharged is null
                    and s.status <> FAILED and (s.verdict is null or s.verdict <> SE))
                    then 1 else 0 end) as usedAttempts,
                sum(case when s.status in (PENDING, JUDGING) then 1 else 0 end) as pending,
                sum(case when s.status = FAILED or (s.status = COMPLETED and
                    (s.verdict = SE or s.verdict is null)) then 1 else 0 end) as errors,
                sum(case when s.status = COMPLETED and s.verdict = AC then 1 else 0 end) as accepted,
                sum(case when s.status = COMPLETED and s.verdict = AC and s.late = false
                    then 1 else 0 end) as onTimeAc,
                sum(case when s.late = true then 1 else 0 end) as lateCount
            from Submission s join AssignmentProblem link on link.id = s.assignmentProblemId
            where link.assignmentId in :assignments and s.userId in :students
            group by s.userId, link.id
            """)
    List<Results> results(Collection<Long> assignments, Collection<Long> students);
}
