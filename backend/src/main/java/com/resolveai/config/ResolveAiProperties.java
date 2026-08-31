package com.resolveai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "resolveai")
public record ResolveAiProperties(
        JwtProperties jwt,
        CorsProperties cors,
        CookieProperties cookie,
        InternalProperties internal,
        AiProperties ai,
        AttachmentsProperties attachments,
        TicketProperties ticket
) {
    public record JwtProperties(String secret, long accessTokenExpirationMinutes, long refreshTokenExpirationDays) {}
    public record CorsProperties(List<String> allowedOrigins) {}
    public record CookieProperties(boolean secure, String sameSite) {}
    public record InternalProperties(String serviceToken) {}
    public record AiProperties(OpenAiProperties openai) {
        public record OpenAiProperties(boolean enabled, String apiUrl, String apiKey, String model, int timeoutMs) {}
    }
    public record AttachmentsProperties(String storagePath) {}
    public record TicketProperties(int reopenWindowDays) {}
}
