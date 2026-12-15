package com.codeforge.backend.assignment.repository;

import com.codeforge.backend.assignment.model.Assignment;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    @Query("select a.classroomId from Assignment a where a.id = :id")
    Optional<Long> findClassroomId(long id);

    @Query("""
            select a from Assignment a where a.classroomId = :classroomId
            and (:staff = true or (a.publishedAt is not null
                and (a.audience = ALL_MEMBERS or :userId member of a.recipients)))
            order by a.id desc
            """)
    Page<Assignment> visible(long classroomId, boolean staff, long userId, Pageable pageable);
}
