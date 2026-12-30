package com.codeforge.backend.contest;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface ContestRepository extends JpaRepository<Contest, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Contest c where c.id = :id")
    Optional<Contest> lockForRegistration(long id);

    @Query("select count(c) > 0 from Contest c where c.id = :id and :userId member of c.participants")
    boolean registered(long id, long userId);
}
