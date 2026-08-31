package com.resolveai.admin;

import com.resolveai.ai.AiProviderConfig;
import com.resolveai.ai.AiProviderConfigRepository;
import com.resolveai.audit.AuditLogRepository;
import com.resolveai.automation.RoutingRule;
import com.resolveai.automation.RoutingRuleRepository;
import com.resolveai.common.BusinessException;
import com.resolveai.common.PageResponse;
import com.resolveai.config.ResolveAiProperties;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMINISTRATOR')")
public class AdminController {

    private final AuditLogRepository auditLogRepository;
    private final RoutingRuleRepository routingRuleRepository;
    private final AiProviderConfigRepository aiProviderConfigRepository;
    private final ResolveAiProperties properties;

    public AdminController(AuditLogRepository auditLogRepository,
                           RoutingRuleRepository routingRuleRepository,
                           AiProviderConfigRepository aiProviderConfigRepository,
                           ResolveAiProperties properties) {
        this.auditLogRepository = auditLogRepository;
        this.routingRuleRepository = routingRuleRepository;
        this.aiProviderConfigRepository = aiProviderConfigRepository;
        this.properties = properties;
    }

    @GetMapping("/audit")
    public PageResponse<AuditLogDto> audit(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var result = auditLogRepository.findAll(PageRequest.of(page, Math.min(size, 100),
                Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.from(result.map(a -> new AuditLogDto(
                a.getId(), a.getActorId(), a.getAction(), a.getEntityType(),
                a.getEntityId(), a.getSummary(), a.getCreatedAt())));
    }

    @GetMapping("/routing-rules")
    public List<RoutingRule> routingRules() {
        return routingRuleRepository.findAll();
    }

    @PostMapping("/routing-rules")
    public RoutingRule createRule(@RequestBody RoutingRule rule) {
        return routingRuleRepository.save(rule);
    }

    @GetMapping("/ai-config")
    @Transactional(readOnly = true)
    public AiConfigDto getAiConfig() {
        return toAiConfigDto(resolveConfig());
    }

    @PatchMapping("/ai-config")
    @Transactional
    public AiConfigDto updateAiConfig(@RequestBody AiConfigPatchRequest request) {
        AiProviderConfig config = resolveConfig();
        if (request.enabled() != null) {
            config.setEnabled(request.enabled());
        }
        if (request.model() != null && !request.model().isBlank()) {
            config.setModel(request.model());
        }
        if (request.timeoutMs() != null) {
            if (request.timeoutMs() < 500 || request.timeoutMs() > 120_000) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_TIMEOUT",
                        "timeoutMs must be between 500 and 120000");
            }
            config.setTimeoutMs(request.timeoutMs());
        }
        if (request.fallbackEnabled() != null && !request.fallbackEnabled()) {
            // Local fallback is always available; disabling is not supported.
            throw new BusinessException(HttpStatus.BAD_REQUEST, "FALLBACK_REQUIRED",
                    "Local deterministic fallback cannot be disabled");
        }
        config.setUpdatedAt(Instant.now());
        return toAiConfigDto(aiProviderConfigRepository.save(config));
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "resolve-ai-backend");
    }

    private AiProviderConfig resolveConfig() {
        return aiProviderConfigRepository.findByProvider("openai")
                .or(() -> aiProviderConfigRepository.findAll().stream().findFirst())
                .orElseGet(this::bootstrapFromProperties);
    }

    private AiProviderConfig bootstrapFromProperties() {
        var openai = properties.ai().openai();
        AiProviderConfig config = new AiProviderConfig();
        config.setProvider("openai");
        config.setEnabled(openai.enabled());
        config.setApiUrl(openai.apiUrl());
        config.setModel(openai.model());
        config.setTimeoutMs(openai.timeoutMs());
        config.setUpdatedAt(Instant.now());
        return aiProviderConfigRepository.save(config);
    }

    private AiConfigDto toAiConfigDto(AiProviderConfig config) {
        return new AiConfigDto(
                config.getProvider(),
                config.isEnabled(),
                config.getModel(),
                config.getTimeoutMs(),
                true
        );
    }

    public record AuditLogDto(java.util.UUID id, java.util.UUID actorId, String action,
                              String entityType, java.util.UUID entityId, String summary,
                              java.time.Instant createdAt) {}

    public record AiConfigDto(String provider, boolean enabled, String model,
                              int timeoutMs, boolean fallbackEnabled) {}

    public record AiConfigPatchRequest(Boolean enabled, String model, Integer timeoutMs,
                                       Boolean fallbackEnabled) {}
}
