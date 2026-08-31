package com.resolveai.ai;

import com.resolveai.ticket.TicketPriority;

import java.math.BigDecimal;
import java.util.List;

public record ClassificationResult(
        TicketPriority priority,
        String category,
        String subcategory,
        List<String> suggestedTags,
        String explanation,
        BigDecimal confidence,
        String provider
) {}
