package com.codeforge.backend.classroom.repository;

import com.codeforge.backend.classroom.model.ClassroomInvite;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ClassroomInviteRepository extends JpaRepository<ClassroomInvite, Long> {
    Optional<ClassroomInvite> findByCode(String code);
    Optional<ClassroomInvite> findByClassroomIdAndId(long classroomId, long id);
    List<ClassroomInvite> findByClassroomIdOrderByIdDesc(long classroomId);
    List<ClassroomInvite> findByClassroomIdAndTargetUserIdAndRevokedFalse(long classroomId, long userId);

    @Query("select i.classroomId from ClassroomInvite i where i.code = :code")
    Optional<Long> findRoomIdByCode(String code);

    @Query("""
            select i from ClassroomInvite i join Classroom c on c.id = i.classroomId
            where c.status = ACTIVE and i.targetUserId = :userId and i.revoked = false
            """)
    List<ClassroomInvite> inbox(long userId);
}
