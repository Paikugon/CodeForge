package com.codeforge.backend.classroom.repository;

import com.codeforge.backend.classroom.dto.ClassroomMemberResponse;
import com.codeforge.backend.classroom.model.ClassroomMember;
import com.codeforge.backend.classroom.model.ClassroomMemberId;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ClassroomMemberRepository extends JpaRepository<ClassroomMember, ClassroomMemberId> {
    @Query("""
            select count(m) from ClassroomMember m where m.classroomId = :id
            and m.userId in :ids and m.role = STUDENT and m.state = 'ACTIVE'
            """)
    long countActiveStudents(long id, Set<Long> ids);

    long countByClassroomIdAndState(long classroomId, String state);

    @Query("""
            select new com.codeforge.backend.classroom.dto.ClassroomMemberResponse(
                m.userId, u.username, m.role, m.state)
            from ClassroomMember m join User u on u.id = m.userId
            where m.classroomId = :id and (m.state = 'ACTIVE' or (:includeBanned = true and m.state = 'BANNED'))
            order by m.userId
            """)
    Page<ClassroomMemberResponse> members(long id, boolean includeBanned, Pageable pageable);
}
