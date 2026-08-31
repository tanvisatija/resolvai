package com.resolveai.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resolveai.config.ResolveAiProperties;
import com.resolveai.ticket.TicketPriority;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(prefix = "resolveai.ai.openai", name = "enabled", havingValue = "true")
public class OpenAiProvider implements TicketIntelligenceProvider {

    private static final Logger log = LoggerFactory.getLogger(OpenAiProvider.class);

    private final ResolveAiProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OpenAiProvider(ResolveAiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.ai().openai().timeoutMs()))
                .build();
    }

    @Override
    public ClassificationResult classify(String title, String description) {
        try {
            var body = Map.of(
                    "model", properties.ai().openai().model(),
                    "messages", List.of(
                            Map.of("role", "system", "content",
                                    "Classify support ticket. Respond JSON: priority(LOW|MEDIUM|HIGH|URGENT), category, explanation"),
                            Map.of("role", "user", "content", title + "\n" + description)
                    ),
                    "response_format", Map.of("type", "json_object")
            );
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(properties.ai().openai().apiUrl()))
                    .header("Authorization", "Bearer " + properties.ai().openai().apiKey())
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofMillis(properties.ai().openai().timeoutMs()))
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new IllegalStateException("OpenAI API error: " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            String content = root.path("choices").path(0).path("message").path("content").asText();
            JsonNode parsed = objectMapper.readTree(content);
            TicketPriority priority = TicketPriority.valueOf(parsed.path("priority").asText("MEDIUM"));
            return new ClassificationResult(
                    priority,
                    parsed.path("category").asText("General"),
                    null,
                    List.of(),
                    parsed.path("explanation").asText("OpenAI classification"),
                    BigDecimal.valueOf(0.9),
                    providerName()
            );
        } catch (Exception e) {
            log.warn("OpenAI classification failed: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    public String providerName() {
        return "OPENAI";
    }
}
