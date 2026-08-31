package com.resolveai.outbox;

import com.resolveai.common.BusinessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OutboxService {

    private final OutboxEventRepository repository;

    public OutboxService(OutboxEventRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public OutboxEvent enqueue(String eventType, String aggregateType, UUID aggregateId,
                               Map<String, Object> payload) {
        OutboxEvent event = new OutboxEvent();
        event.setEventType(eventType);
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setPayload(payload);
        event.setStatus("PENDING");
        return repository.save(event);
    }

    @Transactional(readOnly = true)
    public List<OutboxEvent> fetchPending(int limit) {
        return repository.findByStatusOrderByCreatedAtAsc("PENDING", PageRequest.of(0, limit));
    }

    @Transactional
    public OutboxEvent claim(UUID id, String claimedBy) {
        OutboxEvent event = repository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found"));
        if (!"PENDING".equals(event.getStatus()) && !"FAILED".equals(event.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATE", "Event not claimable");
        }
        event.setStatus("CLAIMED");
        event.setClaimedBy(claimedBy);
        event.setClaimedAt(Instant.now());
        return repository.save(event);
    }

    @Transactional
    public void acknowledge(UUID id) {
        OutboxEvent event = repository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found"));
        event.setStatus("PROCESSED");
        event.setProcessedAt(Instant.now());
        repository.save(event);
    }

    @Transactional
    public void fail(UUID id, String error) {
        OutboxEvent event = repository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found"));
        event.setStatus("FAILED");
        event.setRetryCount(event.getRetryCount() + 1);
        event.setLastError(error);
        repository.save(event);
    }
}
