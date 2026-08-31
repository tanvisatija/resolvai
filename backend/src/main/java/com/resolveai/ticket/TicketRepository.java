package com.resolveai.ticket;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketRepository extends JpaRepository<Ticket, UUID>, JpaSpecificationExecutor<Ticket> {

    Optional<Ticket> findByTicketKey(String ticketKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Ticket t WHERE t.id = :id")
    Optional<Ticket> findByIdForUpdate(@Param("id") UUID id);

    @Query(value = """
            SELECT t.* FROM tickets t
            WHERE t.status != 'DUPLICATE' AND t.status != 'CLOSED'
            AND similarity(t.title, :title) > 0.3
            ORDER BY similarity(t.title, :title) DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Ticket> findSimilarByTitle(@Param("title") String title, @Param("limit") int limit);

    Page<Ticket> findByCustomerId(UUID customerId, Pageable pageable);

    Page<Ticket> findByAssignedEngineerId(UUID engineerId, Pageable pageable);

    Page<Ticket> findByAssignedTeamId(UUID teamId, Pageable pageable);

    @Query("""
            SELECT t FROM Ticket t WHERE t.slaFirstResponseStatus IN ('AT_RISK','BREACHED')
            OR t.slaResolutionStatus IN ('AT_RISK','BREACHED')
            """)
    List<Ticket> findAtRiskOrBreached();

    /** Ids of tickets whose SLA clock can still move. Ids only, so a sweep never loads the world. */
    @Query("""
            SELECT t.id FROM Ticket t
            WHERE t.status NOT IN ('CLOSED','DUPLICATE')
            AND (t.firstResponseDeadline IS NOT NULL OR t.resolutionDeadline IS NOT NULL)
            ORDER BY t.createdAt ASC
            """)
    Page<UUID> findOpenTicketIdsForSlaCheck(Pageable pageable);

    /** Loads everything the SLA evaluator touches, so it can run on a detached-safe graph. */
    @Query("""
            SELECT t FROM Ticket t
            LEFT JOIN FETCH t.slaPolicy
            LEFT JOIN FETCH t.assignedTeam
            LEFT JOIN FETCH t.assignedEngineer
            LEFT JOIN FETCH t.organization
            WHERE t.id = :id
            """)
    Optional<Ticket> findByIdWithSlaContext(@Param("id") UUID id);

    /** Open tickets that have already tripped an SLA threshold, newest first. */
    @Query("""
            SELECT t FROM Ticket t
            LEFT JOIN FETCH t.assignedEngineer
            LEFT JOIN FETCH t.assignedTeam
            LEFT JOIN FETCH t.customer
            WHERE t.status NOT IN ('CLOSED','DUPLICATE')
            AND (t.slaFirstResponseStatus = :status OR t.slaResolutionStatus = :status)
            ORDER BY t.resolutionDeadline ASC NULLS LAST
            """)
    List<Ticket> findOpenBySlaStatus(@Param("status") String status);
}
