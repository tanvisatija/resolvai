package com.resolveai.ticket;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketSlaEventRepository extends JpaRepository<TicketSlaEvent, UUID> {

    Optional<TicketSlaEvent> findByIdempotencyKey(String idempotencyKey);

    List<TicketSlaEvent> findByTicketIdOrderByOccurredAtAsc(UUID ticketId);
}
