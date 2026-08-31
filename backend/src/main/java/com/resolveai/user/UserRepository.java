package com.resolveai.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Page<User> findByRole(com.resolveai.common.Role role, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT COUNT(t) FROM com.resolveai.ticket.Ticket t
            WHERE t.assignedEngineer.id = :engineerId
            AND t.status IN ('ASSIGNED','IN_PROGRESS','WAITING_FOR_CUSTOMER','WAITING_FOR_INTERNAL_TEAM','ESCALATED')
            """)
    long countActiveTickets(@Param("engineerId") UUID engineerId);
}
