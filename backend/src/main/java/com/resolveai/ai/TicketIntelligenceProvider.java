package com.resolveai.ai;

public interface TicketIntelligenceProvider {

    ClassificationResult classify(String title, String description);

    String providerName();
}
