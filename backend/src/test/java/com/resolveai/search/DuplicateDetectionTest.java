package com.resolveai.search;

import com.resolveai.support.AbstractIntegrationTest;
import com.resolveai.ticket.TicketRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DuplicateDetectionTest extends AbstractIntegrationTest {

    @Autowired
    private SearchService searchService;

    @Autowired
    private TicketRepository ticketRepository;

    @Test
    void findDuplicatesReturnsSimilarProductionOutageTickets() {
        var results = searchService.findDuplicates("Production outage - cannot login");
        assertFalse(results.isEmpty());
    }

    @Test
    void findDuplicatesReturnsEmptyForUnrelatedTitle() {
        var results = searchService.findDuplicates("xyzzy completely unrelated topic 12345");
        assertTrue(results.isEmpty());
    }
}
