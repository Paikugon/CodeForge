package com.codeforge.backend.classroom.repository;

import com.codeforge.backend.classroom.dto.ClassroomMemberResponse;
import com.codeforge.backend.classroom.model.ClassroomMember;
import com.codeforge.backend.classroom.model.ClassroomMemberId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ClassroomMemberRepository extends JpaRepository<ClassroomMember, ClassroomMemberId> {
    long countByClassroomIdAndState(long classroomId, String state);

    @Query("""
            select new com.codeforge.backend.classroom.dto.ClassroomMemberResponse(
                m.userId, u.username, m.role, m.state)
            from ClassroomMember m join User u on u.id = m.userId
            where m.classroomId = :id and (m.state = 'ACTIVE' or (:includeBanned = true and m.state = 'BANNED'))
            order by m.userId
            """)
    List<ClassroomMemberResponse> members(long id, boolean includeBanned);
}
