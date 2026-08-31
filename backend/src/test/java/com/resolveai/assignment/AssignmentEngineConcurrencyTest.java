package com.resolveai.assignment;

import com.resolveai.support.AbstractIntegrationTest;
import com.resolveai.ticket.Ticket;
import com.resolveai.ticket.TicketPriority;
import com.resolveai.ticket.TicketRepository;
import com.resolveai.ticket.TicketStatus;
import com.resolveai.user.User;
import com.resolveai.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssignmentEngineConcurrencyTest extends AbstractIntegrationTest {

    @Autowired
    private AssignmentEngine assignmentEngine;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void concurrentAcceptRespectsEngineerCapacity() throws InterruptedException {
        User engineer = userRepository.findByEmail("engineer@resolveai.dev").orElseThrow();
        engineer.setMaxConcurrentTickets(1);
        userRepository.save(engineer);

        Ticket ticket1 = createTicket("Concurrency ticket 1");
        Ticket ticket2 = createTicket("Concurrency ticket 2");

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();

        Runnable accept = () -> {
            try {
                start.await();
                assignmentEngine.acceptAssignment(ticket1.getId(), engineer.getId());
                successes.incrementAndGet();
            } catch (Exception ex) {
                failures.incrementAndGet();
            }
        };

        executor.submit(accept);
        executor.submit(() -> {
            try {
                start.await();
                assignmentEngine.acceptAssignment(ticket2.getId(), engineer.getId());
                successes.incrementAndGet();
            } catch (Exception ex) {
                failures.incrementAndGet();
            }
        });

        start.countDown();
        executor.shutdown();
        while (!executor.isTerminated()) {
            Thread.sleep(50);
        }

        assertEquals(1, successes.get());
        assertEquals(1, failures.get());
        assertTrue(userRepository.countActiveTickets(engineer.getId()) <= engineer.getMaxConcurrentTickets());
    }

    private Ticket createTicket(String title) {
        User customer = userRepository.findByEmail("customer@resolveai.dev").orElseThrow();
        Ticket ticket = new Ticket();
        ticket.setTicketKey("RAI-" + UUID.randomUUID().toString().substring(0, 8));
        ticket.setTitle(title);
        ticket.setDescription("Concurrency test ticket");
        ticket.setCustomer(customer);
        ticket.setPriority(TicketPriority.MEDIUM);
        ticket.setStatus(TicketStatus.TRIAGED);
        ticket.setChannel("WEB");
        return ticketRepository.save(ticket);
    }
}
