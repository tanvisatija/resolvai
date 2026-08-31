package com.resolveai.ai;

import com.resolveai.ticket.TicketPriority;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LocalDeterministicProviderTest {

    private final LocalDeterministicProvider provider = new LocalDeterministicProvider();

    @Test
    void classifiesOutageAsUrgent() {
        ClassificationResult result = provider.classify(
                "Production outage",
                "All users cannot login since 9am. Critical production down."
        );
        assertEquals(TicketPriority.URGENT, result.priority());
        assertEquals("LOCAL_DETERMINISTIC", result.provider());
    }

    @Test
    void classifiesGenericAsMedium() {
        ClassificationResult result = provider.classify(
                "Question about feature",
                "How do I change my notification preferences in the dashboard?"
        );
        assertEquals(TicketPriority.MEDIUM, result.priority());
    }
}
