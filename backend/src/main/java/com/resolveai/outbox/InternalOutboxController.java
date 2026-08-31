package com.resolveai.outbox;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/internal/outbox")
public class InternalOutboxController {

    private final OutboxService outboxService;

    public InternalOutboxController(OutboxService outboxService) {
        this.outboxService = outboxService;
    }

    @GetMapping("/pending")
    public List<OutboxEvent> pending(@RequestParam(defaultValue = "50") int limit) {
        return outboxService.fetchPending(limit);
    }

    @PostMapping("/{id}/claim")
    public OutboxEvent claim(@PathVariable UUID id, @RequestBody ClaimRequest request) {
        return outboxService.claim(id, request.claimedBy());
    }

    @PostMapping("/{id}/ack")
    public void ack(@PathVariable UUID id) {
        outboxService.acknowledge(id);
    }

    @PostMapping("/{id}/fail")
    public void fail(@PathVariable UUID id, @RequestBody FailRequest request) {
        outboxService.fail(id, request.error());
    }

    public record ClaimRequest(String claimedBy) {}
    public record FailRequest(String error) {}
}
