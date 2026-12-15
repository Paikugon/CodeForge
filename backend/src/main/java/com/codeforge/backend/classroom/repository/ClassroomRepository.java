package com.codeforge.backend.classroom.repository;

import com.codeforge.backend.classroom.model.Classroom;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ClassroomRepository extends JpaRepository<Classroom, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Classroom c where c.id = :id")
    Optional<Classroom> findByIdForUpdate(long id);

    @Query("""
            select c from Classroom c where c.visibility = PUBLIC and c.status = ACTIVE
            and lower(c.name) like lower(:pattern) order by c.id desc
            """)
    Page<Classroom> browse(String pattern, Pageable pageable);

    @Query("""
            select c from Classroom c join ClassroomMember m on m.classroomId = c.id
            where m.userId = :userId and m.state = 'ACTIVE' and c.status in (ACTIVE, ARCHIVED)
            order by c.id desc
            """)
    Page<Classroom> mine(long userId, Pageable pageable);
}
