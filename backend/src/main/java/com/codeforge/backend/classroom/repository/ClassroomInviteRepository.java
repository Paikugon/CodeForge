package com.codeforge.backend.classroom.repository;

import com.codeforge.backend.classroom.model.ClassroomInvite;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ClassroomInviteRepository extends JpaRepository<ClassroomInvite, Long> {
    Optional<ClassroomInvite> findByCode(String code);
    Optional<ClassroomInvite> findByClassroomIdAndId(long classroomId, long id);
    Page<ClassroomInvite> findByClassroomIdOrderByIdDesc(long classroomId, Pageable pageable);
    List<ClassroomInvite> findByClassroomIdAndTargetUserIdAndRevokedFalse(long classroomId, long userId);

    @Query("select i.classroomId from ClassroomInvite i where i.code = :code")
    Optional<Long> findRoomIdByCode(String code);

    @Query("""
            select i from ClassroomInvite i join Classroom c on c.id = i.classroomId
            where c.status = ACTIVE and i.targetUserId = :userId and i.revoked = false
              and (i.expiresAt is null or i.expiresAt > :now)
              and (i.maxUses is null or i.uses < i.maxUses)
            order by i.id desc
            """)
    Page<ClassroomInvite> inbox(long userId, OffsetDateTime now, Pageable pageable);
}
