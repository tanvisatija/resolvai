package com.resolveai.ai;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class IntelligenceService {

    private final LocalDeterministicProvider localProvider;
    private final ObjectProvider<OpenAiProvider> openAiProvider;

    public IntelligenceService(LocalDeterministicProvider localProvider,
                               ObjectProvider<OpenAiProvider> openAiProvider) {
        this.localProvider = localProvider;
        this.openAiProvider = openAiProvider;
    }

    public ClassificationResult classify(String title, String description) {
        OpenAiProvider openAi = openAiProvider.getIfAvailable();
        if (openAi != null) {
            try {
                return openAi.classify(title, description);
            } catch (Exception ignored) {
                // fallback to local
            }
        }
        return localProvider.classify(title, description);
    }

    /**
     * Deterministic troubleshooting suggestions derived from ticket text/category.
     * Does not invent metrics — suggestions are heuristic playbook steps.
     */
    public List<Suggestion> suggestTroubleshooting(String title, String description, String category) {
        String combined = ((title != null ? title : "") + " " + (description != null ? description : ""))
                .toLowerCase(Locale.ROOT);
        String cat = category != null ? category : "General";
        List<Suggestion> suggestions = new ArrayList<>();

        suggestions.add(new Suggestion(
                "checklist",
                "Gather reproduction details",
                "Confirm affected product, environment, approximate start time, and whether the issue is intermittent or continuous."
        ));

        if (combined.contains("login") || combined.contains("auth") || combined.contains("password")
                || "Authentication".equalsIgnoreCase(cat)) {
            suggestions.add(new Suggestion(
                    "auth",
                    "Authentication checks",
                    "Verify identity provider status, recent password resets, lockouts, MFA enrollment, and whether the failure is user-specific or org-wide."
            ));
        }
        if (combined.contains("api") || combined.contains("integration") || "Integration".equalsIgnoreCase(cat)) {
            suggestions.add(new Suggestion(
                    "integration",
                    "API / integration checks",
                    "Inspect recent deploy/changelog, auth tokens/scopes, rate limits, and sample failing request/response correlation IDs."
            ));
        }
        if (combined.contains("slow") || combined.contains("performance") || "Performance".equalsIgnoreCase(cat)) {
            suggestions.add(new Suggestion(
                    "performance",
                    "Performance triage",
                    "Capture latency samples, identify whether DB, network, or app CPU is elevated, and note any concurrent batch jobs."
            ));
        }
        if (combined.contains("billing") || combined.contains("invoice") || "Billing".equalsIgnoreCase(cat)) {
            suggestions.add(new Suggestion(
                    "billing",
                    "Billing verification",
                    "Confirm plan entitlement, recent invoice status, and whether the failure correlates with a payment method change."
            ));
        }
        if (combined.contains("outage") || combined.contains("down") || combined.contains("all users")) {
            suggestions.add(new Suggestion(
                    "incident",
                    "Incident response",
                    "Declare severity, check health endpoints/dependencies, and communicate status while preserving an incident timeline."
            ));
        }

        suggestions.add(new Suggestion(
                "knowledge",
                "Search knowledge base",
                "Look for published articles matching the title keywords and link relevant runbooks before escalating."
        ));

        return suggestions;
    }

    public record Suggestion(String type, String title, String content) {}
}
