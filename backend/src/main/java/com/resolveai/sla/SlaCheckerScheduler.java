package com.resolveai.sla;

import com.resolveai.ticket.TicketRepository;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Sweeps open tickets for SLA warnings and breaches. ShedLock keeps a single instance sweeping at a
 * time; the work is paged so a large backlog never has to fit in one heap.
 */
@Component
public class SlaCheckerScheduler {

    private static final Logger log = LoggerFactory.getLogger(SlaCheckerScheduler.class);

    private static final int PAGE_SIZE = 200;
    /** Ceiling on pages per sweep so one tick cannot run past the ShedLock lease. */
    private static final int MAX_PAGES_PER_RUN = 50;

    private final TicketRepository ticketRepository;
    private final SlaService slaService;

    public SlaCheckerScheduler(TicketRepository ticketRepository, SlaService slaService) {
        this.ticketRepository = ticketRepository;
        this.slaService = slaService;
    }

    @Scheduled(fixedRateString = "${resolveai.sla.check-interval-ms:60000}")
    @SchedulerLock(name = "slaChecker", lockAtLeastFor = "PT30S", lockAtMostFor = "PT5M")
    public void checkSlas() {
        int checked = 0;
        for (int pageNumber = 0; pageNumber < MAX_PAGES_PER_RUN; pageNumber++) {
            // Each id is re-read and evaluated in its own transaction, so a single failure is
            // contained and the sweep keeps its memory flat regardless of backlog size.
            Pageable pageable = PageRequest.of(pageNumber, PAGE_SIZE);
            Page<UUID> page = ticketRepository.findOpenTicketIdsForSlaCheck(pageable);
            for (UUID ticketId : page.getContent()) {
                try {
                    slaService.checkTicketSla(ticketId);
                    checked++;
                } catch (RuntimeException e) {
                    // One bad ticket must not abort the sweep for every other ticket.
                    log.error("SLA check failed for ticket {}", ticketId, e);
                }
            }
            if (!page.hasNext()) {
                break;
            }
        }
        if (checked > 0) {
            log.debug("SLA sweep evaluated {} open tickets", checked);
        }
    }
}
