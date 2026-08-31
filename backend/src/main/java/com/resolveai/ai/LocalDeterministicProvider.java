package com.resolveai.ai;

import com.resolveai.ticket.TicketPriority;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class LocalDeterministicProvider implements TicketIntelligenceProvider {

    private static final Set<String> URGENT_KEYWORDS = Set.of(
            "outage", "down", "critical", "all users", "production", "cannot login",
            "cannot log in", "data loss", "security breach", "emergency"
    );

    private static final Set<String> HIGH_KEYWORDS = Set.of(
            "error", "broken", "failed", "blocking", "urgent", "major"
    );

    @Override
    public ClassificationResult classify(String title, String description) {
        String combined = (title + " " + description).toLowerCase(Locale.ROOT);
        TicketPriority priority = TicketPriority.MEDIUM;
        String explanation = "Default classification based on keyword analysis";

        if (containsAny(combined, URGENT_KEYWORDS)) {
            priority = TicketPriority.URGENT;
            explanation = "Detected outage or critical impact keywords";
        } else if (containsAny(combined, HIGH_KEYWORDS)) {
            priority = TicketPriority.HIGH;
            explanation = "Detected high-severity keywords";
        } else if (combined.length() < 50) {
            priority = TicketPriority.LOW;
            explanation = "Short description suggests low priority";
        }

        String category = inferCategory(combined);
        List<String> tags = inferTags(combined);

        return new ClassificationResult(
                priority,
                category,
                null,
                tags,
                explanation,
                BigDecimal.valueOf(0.85),
                providerName()
        );
    }

    private boolean containsAny(String text, Set<String> keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String inferCategory(String text) {
        if (text.contains("login") || text.contains("auth") || text.contains("password")) {
            return "Authentication";
        }
        if (text.contains("billing") || text.contains("invoice") || text.contains("payment")) {
            return "Billing";
        }
        if (text.contains("api") || text.contains("integration")) {
            return "Integration";
        }
        if (text.contains("performance") || text.contains("slow")) {
            return "Performance";
        }
        return "General";
    }

    private List<String> inferTags(String text) {
        List<String> tags = new ArrayList<>();
        if (text.contains("production")) tags.add("production");
        if (text.contains("login")) tags.add("login");
        if (text.contains("api")) tags.add("api");
        return tags;
    }

    @Override
    public String providerName() {
        return "LOCAL_DETERMINISTIC";
    }
}
