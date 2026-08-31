package com.resolveai.notification;

import com.resolveai.common.BusinessException;
import com.resolveai.common.PageResponse;
import com.resolveai.common.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> list(Boolean read, int page, int size, String sort) {
        UUID userId = SecurityUtils.currentUserId();
        PageRequest pageable = PageRequest.of(page, Math.min(size, 100), parseSort(sort));
        Page<Notification> result = read != null
                ? repository.findByUserIdAndReadOrderByCreatedAtDesc(userId, read, pageable)
                : repository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        return PageResponse.from(result.map(NotificationDto::from));
    }

    @Transactional
    public void markRead(UUID id) {
        UUID userId = SecurityUtils.currentUserId();
        Notification notification = repository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Notification not found"));
        if (!notification.getUserId().equals(userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied");
        }
        notification.setRead(true);
        repository.save(notification);
    }

    @Transactional
    public void markAllRead() {
        repository.markAllRead(SecurityUtils.currentUserId());
    }

    @Transactional
    public Notification create(UUID userId, String title, String body, String eventType,
                               String entityType, UUID entityId) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setBody(body);
        notification.setEventType(eventType);
        notification.setEntityType(entityType);
        notification.setEntityId(entityId);
        notification.setRead(false);
        return repository.save(notification);
    }

    private Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        String[] parts = sort.split(",");
        Sort.Direction direction = parts.length > 1 && "asc".equalsIgnoreCase(parts[1])
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, parts[0]);
    }

    public record NotificationDto(
            UUID id,
            String type,
            String title,
            String body,
            boolean read,
            String createdAt,
            UUID ticketId
    ) {
        static NotificationDto from(Notification n) {
            UUID ticketId = "Ticket".equals(n.getEntityType()) ? n.getEntityId() : null;
            return new NotificationDto(
                    n.getId(),
                    n.getEventType(),
                    n.getTitle(),
                    n.getBody(),
                    n.isRead(),
                    n.getCreatedAt().toString(),
                    ticketId
            );
        }
    }
}
