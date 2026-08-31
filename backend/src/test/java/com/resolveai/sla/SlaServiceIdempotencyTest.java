package com.resolveai.sla;

import com.resolveai.outbox.OutboxEvent;
import com.resolveai.outbox.OutboxService;
import com.resolveai.support.AbstractIntegrationTest;
import com.resolveai.ticket.Ticket;
import com.resolveai.ticket.TicketPriority;
import com.resolveai.ticket.TicketRepository;
import com.resolveai.ticket.TicketSlaEventRepository;
import com.resolveai.ticket.TicketStatus;
import com.resolveai.user.User;
import com.resolveai.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SlaServiceIdempotencyTest extends AbstractIntegrationTest {

    @Autowired
    private SlaService slaService;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TicketSlaEventRepository slaEventRepository;

    @Test
    void recordEventIsIdempotent() {
        User customer = userRepository.findByEmail("customer@resolveai.dev").orElseThrow();
        Ticket ticket = new Ticket();
        ticket.setTicketKey("RAI-TEST-SLA");
        ticket.setTitle("SLA idempotency test");
        ticket.setDescription("Testing duplicate SLA events");
        ticket.setCustomer(customer);
        ticket.setPriority(TicketPriority.MEDIUM);
        ticket.setStatus(TicketStatus.IN_PROGRESS);
        ticket.setChannel("WEB");
        ticket = ticketRepository.save(ticket);

        String key = ticket.getId() + ":FIRST_RESPONSE:WARNING";
        slaService.recordEvent(ticket, "WARNING", "FIRST_RESPONSE", key);
        slaService.recordEvent(ticket, "WARNING", "FIRST_RESPONSE", key);

        long count = slaEventRepository.findAll().stream()
                .filter(e -> key.equals(e.getIdempotencyKey()))
                .count();
        assertEquals(1, count);
    }
}
