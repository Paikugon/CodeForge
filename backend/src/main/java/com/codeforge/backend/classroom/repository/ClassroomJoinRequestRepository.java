package com.codeforge.backend.classroom.repository;

import com.codeforge.backend.classroom.dto.JoinRequestResponse;
import com.codeforge.backend.classroom.model.ClassroomJoinRequest;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ClassroomJoinRequestRepository extends JpaRepository<ClassroomJoinRequest, Long> {
    boolean existsByClassroomIdAndUserId(long classroomId, long userId);
    void deleteByClassroomIdAndUserId(long classroomId, long userId);
    Optional<ClassroomJoinRequest> findByClassroomIdAndId(long classroomId, long id);

    @Query("""
            select new com.codeforge.backend.classroom.dto.JoinRequestResponse(
                r.id, r.userId, u.username, r.createdAt)
            from ClassroomJoinRequest r join User u on u.id = r.userId
            where r.classroomId = :id order by r.id
            """)
    Page<JoinRequestResponse> requests(long id, Pageable pageable);
}
