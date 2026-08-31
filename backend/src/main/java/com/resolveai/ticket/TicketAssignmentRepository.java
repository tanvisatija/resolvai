package com.resolveai.ticket;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TicketAssignmentRepository extends JpaRepository<TicketAssignment, UUID> {

    List<TicketAssignment> findByTicketIdOrderByCreatedAtDesc(UUID ticketId);
}
