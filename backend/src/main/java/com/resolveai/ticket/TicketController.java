package com.resolveai.ticket;

import com.resolveai.ai.IntelligenceService;
import com.resolveai.assignment.AssignmentEngine;
import com.resolveai.common.PageResponse;
import com.resolveai.common.SecurityUtils;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final TicketBulkService ticketBulkService;
    private final AssignmentEngine assignmentEngine;
    private final IntelligenceService intelligenceService;

    public TicketController(TicketService ticketService,
                            TicketBulkService ticketBulkService,
                            AssignmentEngine assignmentEngine,
                            IntelligenceService intelligenceService) {
        this.ticketService = ticketService;
        this.ticketBulkService = ticketBulkService;
        this.assignmentEngine = assignmentEngine;
        this.intelligenceService = intelligenceService;
    }

    /**
     * Ticket queue. {@code status} and {@code priority} accept comma-separated lists so a queue view
     * can ask for several at once; {@code q} does a contains-match over key, title, and description.
     */
    @GetMapping
    public PageResponse<TicketService.TicketSummary> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) UUID teamId,
            @RequestParam(required = false) UUID assignedTo,
            @RequestParam(required = false) Boolean unassigned,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String slaStatus,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdTo,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ticketService.list(new TicketService.TicketQuery(status, priority, teamId, assignedTo,
                unassigned, category, slaStatus, q, createdFrom, createdTo, sort, page, size));
    }

    @PostMapping
    public ResponseEntity<TicketService.CreateTicketResponse> create(
            @RequestBody TicketService.CreateTicketRequest request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "Idempotency-Key", required = false) String altIdempotencyKey) {
        String key = idempotencyKey != null && !idempotencyKey.isBlank() ? idempotencyKey : altIdempotencyKey;
        return ResponseEntity.status(HttpStatus.CREATED).body(ticketService.create(request, key));
    }

    @GetMapping("/{id}")
    public TicketService.TicketDetail get(@PathVariable UUID id) {
        return ticketService.get(id);
    }

    /** Triage edit: priority, category, product, impact, tags, owning team. */
    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPPORT_ENGINEER','SUPPORT_MANAGER','ADMINISTRATOR')")
    public TicketService.TicketDetail update(@PathVariable UUID id,
                                             @RequestBody TicketService.UpdateTicketRequest request) {
        return ticketService.update(id, request);
    }

    @PostMapping("/{id}/transitions")
    public TicketService.TicketDetail transition(@PathVariable UUID id,
                                                 @RequestBody TicketService.TransitionRequest request) {
        return ticketService.transition(id, request);
    }

    /** Applies one operation to many tickets, reporting per-ticket success. */
    @PostMapping("/bulk")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public TicketService.BulkResult bulk(@RequestBody TicketService.BulkRequest request) {
        return ticketBulkService.bulkUpdate(request);
    }

    @PostMapping("/{id}/rate")
    public void rate(@PathVariable UUID id, @RequestBody RateRequest request) {
        ticketService.rate(id, request.rating(), request.comment());
    }

    @PostMapping("/{id}/merge")
    @PreAuthorize("hasAnyRole('SUPPORT_ENGINEER','SUPPORT_MANAGER','ADMINISTRATOR')")
    public TicketService.TicketDetail merge(@PathVariable UUID id, @RequestBody MergeRequest request) {
        return ticketService.mergeDuplicate(id, request.canonicalTicketId());
    }

    @GetMapping("/{id}/duplicates")
    @PreAuthorize("hasAnyRole('SUPPORT_ENGINEER','SUPPORT_MANAGER','ADMINISTRATOR')")
    public List<TicketService.TicketSummary> duplicates(@PathVariable UUID id) {
        TicketService.TicketDetail detail = ticketService.get(id);
        return ticketService.findDuplicates(detail.summary().title());
    }

    @GetMapping("/{id}/suggestions")
    @PreAuthorize("hasAnyRole('SUPPORT_ENGINEER','SUPPORT_MANAGER','ADMINISTRATOR')")
    public Map<String, List<IntelligenceService.Suggestion>> suggestions(@PathVariable UUID id) {
        TicketService.TicketDetail detail = ticketService.get(id);
        List<IntelligenceService.Suggestion> suggestions = intelligenceService.suggestTroubleshooting(
                detail.summary().title(),
                detail.description(),
                detail.summary().category());
        return Map.of("suggestions", suggestions);
    }

    @GetMapping("/{id}/assignments")
    @PreAuthorize("hasAnyRole('SUPPORT_ENGINEER','SUPPORT_MANAGER','ADMINISTRATOR')")
    public List<TicketService.AssignmentHistoryDto> assignments(@PathVariable UUID id) {
        return ticketService.getAssignments(id);
    }

    @GetMapping("/{id}/messages")
    public List<TicketService.MessageDto> messages(@PathVariable UUID id) {
        return ticketService.getMessages(id);
    }

    @PostMapping("/{id}/messages")
    public TicketService.MessageDto addMessage(@PathVariable UUID id,
                                               @RequestBody TicketService.AddMessageRequest request) {
        return ticketService.addMessage(id, request);
    }

    // ---------------------------------------------------------------- attachments

    @GetMapping("/{id}/attachments")
    public List<TicketService.AttachmentDto> attachments(@PathVariable UUID id) {
        return ticketService.listAttachments(id);
    }

    @PostMapping("/{id}/attachments")
    public TicketService.AttachmentDto upload(@PathVariable UUID id,
                                              @RequestParam("file") MultipartFile file) throws IOException {
        return ticketService.uploadAttachment(id, file);
    }

    /**
     * Streams an attachment back. Served as an attachment with a fixed content type so a stored file
     * can never be rendered inline as active content in the dashboard's origin.
     */
    @GetMapping("/{id}/attachments/{attachmentId}")
    public ResponseEntity<ByteArrayResource> download(@PathVariable UUID id,
                                                      @PathVariable UUID attachmentId) throws IOException {
        TicketService.DownloadedAttachment file = ticketService.downloadAttachment(id, attachmentId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.content().length)
                .body(new ByteArrayResource(file.content()));
    }

    @DeleteMapping("/{id}/attachments/{attachmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAttachment(@PathVariable UUID id, @PathVariable UUID attachmentId) {
        ticketService.deleteAttachment(id, attachmentId);
    }

    // ---------------------------------------------------------------- assignment

    @PostMapping("/{id}/assignments/accept")
    @PreAuthorize("hasRole('SUPPORT_ENGINEER')")
    public AssignmentEngine.AssignmentResult accept(@PathVariable UUID id) {
        return assignmentEngine.acceptAssignment(id, SecurityUtils.currentUserId());
    }

    @PostMapping("/{id}/assignments")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public AssignmentEngine.AssignmentResult manualAssign(@PathVariable UUID id,
                                                          @RequestBody ManualAssignRequest request) {
        return assignmentEngine.manualAssign(id, request.engineerId(), SecurityUtils.currentUserId());
    }

    public record RateRequest(int rating, String comment) {}
    public record MergeRequest(UUID canonicalTicketId) {}
    public record ManualAssignRequest(UUID engineerId) {}
}
