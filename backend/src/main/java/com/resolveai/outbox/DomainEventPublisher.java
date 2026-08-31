package com.resolveai.outbox;

import com.resolveai.notification.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class DomainEventPublisher {

    private final OutboxService outboxService;
    private final NotificationService notificationService;

    public DomainEventPublisher(OutboxService outboxService, NotificationService notificationService) {
        this.outboxService = outboxService;
        this.notificationService = notificationService;
    }

    @Transactional
    public void publish(String eventType, String aggregateType, UUID aggregateId,
                        UUID notifyUserId, String title, String body, Map<String, Object> extra) {
        Map<String, Object> payload = new HashMap<>();
        if (extra != null) {
            payload.putAll(extra);
        }
        if (notifyUserId != null) {
            payload.put("userId", notifyUserId.toString());
            payload.put("title", title);
            payload.put("body", body);
            notificationService.create(notifyUserId, title, body, eventType, aggregateType, aggregateId);
        }
        outboxService.enqueue(eventType, aggregateType, aggregateId, payload);
    }
}
