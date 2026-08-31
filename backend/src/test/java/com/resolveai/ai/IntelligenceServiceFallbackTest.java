package com.resolveai.ai;

import com.resolveai.ticket.TicketPriority;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IntelligenceServiceFallbackTest {

    @Test
    void fallsBackToLocalWhenOpenAiUnavailable() {
        LocalDeterministicProvider local = new LocalDeterministicProvider();
        ObjectProvider<OpenAiProvider> emptyProvider = new ObjectProvider<>() {
            @Override
            public OpenAiProvider getObject(Object... args) {
                return null;
            }

            @Override
            public OpenAiProvider getIfAvailable() {
                return null;
            }

            @Override
            public OpenAiProvider getIfUnique() {
                return null;
            }

            @Override
            public OpenAiProvider getObject() {
                return null;
            }
        };

        IntelligenceService service = new IntelligenceService(local, emptyProvider);
        ClassificationResult result = service.classify("Production outage", "All users down since 9am");
        assertEquals(TicketPriority.URGENT, result.priority());
        assertEquals("LOCAL_DETERMINISTIC", result.provider());
    }
}
