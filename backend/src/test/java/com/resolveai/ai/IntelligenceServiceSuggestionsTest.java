package com.resolveai.ai;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IntelligenceServiceSuggestionsTest {

    private static ObjectProvider<OpenAiProvider> emptyOpenAi() {
        return new ObjectProvider<>() {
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
    }

    @Test
    void suggestTroubleshootingIncludesAuthPlaybookForLoginIssues() {
        IntelligenceService service = new IntelligenceService(new LocalDeterministicProvider(), emptyOpenAi());
        List<IntelligenceService.Suggestion> suggestions =
                service.suggestTroubleshooting("Cannot log in", "Password reset failed for SSO users", "Authentication");

        assertFalse(suggestions.isEmpty());
        assertTrue(suggestions.stream().anyMatch(s -> "auth".equals(s.type())));
        assertTrue(suggestions.stream().anyMatch(s -> "checklist".equals(s.type())));
    }

    @Test
    void suggestTroubleshootingIncludesIncidentPlaybookForOutage() {
        IntelligenceService service = new IntelligenceService(new LocalDeterministicProvider(), emptyOpenAi());
        List<IntelligenceService.Suggestion> suggestions =
                service.suggestTroubleshooting("Production outage", "All users down since 9am", "General");

        assertTrue(suggestions.stream().anyMatch(s -> "incident".equals(s.type())));
    }
}
