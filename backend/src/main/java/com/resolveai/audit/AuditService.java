package com.resolveai.audit;

import com.resolveai.common.CorrelationIdFilter;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void log(UUID actorId, String action, String entityType, UUID entityId,
                    Map<String, Object> before, Map<String, Object> after, String summary) {
        AuditLog entry = new AuditLog();
        entry.setActorId(actorId);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setCorrelationId(MDC.get(CorrelationIdFilter.MDC_KEY));
        entry.setBeforeValue(before);
        entry.setAfterValue(after);
        entry.setSummary(summary);
        auditLogRepository.save(entry);
    }
}
