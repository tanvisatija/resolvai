package com.resolveai.ticket;

import com.resolveai.ai.ClassificationResult;
import com.resolveai.ai.IntelligenceService;
import com.resolveai.assignment.AssignmentEngine;
import com.resolveai.audit.AuditService;
import com.resolveai.auth.UserPrincipal;
import com.resolveai.automation.RoutingRule;
import com.resolveai.automation.RoutingRuleRepository;
import com.resolveai.common.BusinessException;
import com.resolveai.common.HtmlSanitizer;
import com.resolveai.common.IdempotencyRecord;
import com.resolveai.common.IdempotencyRecordRepository;
import com.resolveai.common.PageResponse;
import com.resolveai.common.Role;
import com.resolveai.common.SecurityUtils;
import com.resolveai.config.ResolveAiProperties;
import com.resolveai.knowledge.KnowledgeService;
import com.resolveai.outbox.DomainEventPublisher;
import com.resolveai.sla.SlaPolicy;
import com.resolveai.sla.SlaService;
import com.resolveai.team.Team;
import com.resolveai.team.TeamRepository;
import com.resolveai.user.User;
import com.resolveai.user.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);

    /** Keeps a single ticket from being turned into an unbounded tag dump. */
    private static final int MAX_TAGS_PER_TICKET = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final long MAX_ATTACHMENT_BYTES = 10L * 1024 * 1024;
    private static final int MAX_ATTACHMENTS_PER_TICKET = 20;

    /** Allow-list rather than a block-list: anything not named here cannot be stored. */
    private static final Set<String> ALLOWED_ATTACHMENT_TYPES = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp",
            "application/pdf", "text/plain", "text/csv",
            "application/json", "application/zip", "application/x-zip-compressed",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword", "application/vnd.ms-excel",
            "application/octet-stream");
    private static final Sort SORT_NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

    private final TicketRepository ticketRepository;
    private final TicketMessageRepository messageRepository;
    private final TicketAttachmentRepository attachmentRepository;
    private final TicketAssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final RoutingRuleRepository routingRuleRepository;
    private final TicketKeyGenerator keyGenerator;
    private final IntelligenceService intelligenceService;
    private final SlaService slaService;
    private final AssignmentEngine assignmentEngine;
    private final TicketAccessService accessService;
    private final AuditService auditService;
    private final DomainEventPublisher eventPublisher;
    private final HtmlSanitizer htmlSanitizer;
    private final ResolveAiProperties properties;
    private final KnowledgeService knowledgeService;
    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final ObjectMapper objectMapper;

    public TicketService(TicketRepository ticketRepository,
                         TicketMessageRepository messageRepository,
                         TicketAttachmentRepository attachmentRepository,
                         TicketAssignmentRepository assignmentRepository,
                         UserRepository userRepository,
                         TeamRepository teamRepository,
                         RoutingRuleRepository routingRuleRepository,
                         TicketKeyGenerator keyGenerator,
                         IntelligenceService intelligenceService,
                         SlaService slaService,
                         AssignmentEngine assignmentEngine,
                         TicketAccessService accessService,
                         AuditService auditService,
                         DomainEventPublisher eventPublisher,
                         HtmlSanitizer htmlSanitizer,
                         ResolveAiProperties properties,
                         KnowledgeService knowledgeService,
                         IdempotencyRecordRepository idempotencyRecordRepository,
                         ObjectMapper objectMapper) {
        this.ticketRepository = ticketRepository;
        this.messageRepository = messageRepository;
        this.attachmentRepository = attachmentRepository;
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.routingRuleRepository = routingRuleRepository;
        this.keyGenerator = keyGenerator;
        this.intelligenceService = intelligenceService;
        this.slaService = slaService;
        this.assignmentEngine = assignmentEngine;
        this.accessService = accessService;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
        this.htmlSanitizer = htmlSanitizer;
        this.properties = properties;
        this.knowledgeService = knowledgeService;
        this.idempotencyRecordRepository = idempotencyRecordRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public CreateTicketResponse create(CreateTicketRequest request) {
        return create(request, null);
    }

    @Transactional
    public CreateTicketResponse create(CreateTicketRequest request, String idempotencyKey) {
        UserPrincipal principal = SecurityUtils.currentUser();
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = idempotencyRecordRepository
                    .findByIdempotencyKeyAndUserIdAndScope(idempotencyKey.trim(), principal.id(), "POST:/tickets");
            if (existing.isPresent()) {
                try {
                    return objectMapper.readValue(existing.get().getResponseJson(), CreateTicketResponse.class);
                } catch (JsonProcessingException e) {
                    throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "IDEMPOTENCY_CORRUPT",
                            "Stored idempotent response could not be read");
                }
            }
        }

        User customer = userRepository.findById(principal.id())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "User not found"));

        ClassificationResult classification = intelligenceService.classify(request.title(), request.description());

        Ticket ticket = new Ticket();
        ticket.setTicketKey(keyGenerator.nextKey());
        ticket.setTitle(htmlSanitizer.sanitizePlainText(request.title()));
        ticket.setDescription(htmlSanitizer.sanitize(request.description()));
        ticket.setCustomer(customer);
        ticket.setOrganization(customer.getOrganization());
        ticket.setProduct(request.product());
        ticket.setImpact(request.impact());
        ticket.setAffectedUsersCount(request.affectedUsersCount());
        ticket.setChannel(request.channel() != null ? request.channel() : "WEB");
        ticket.setPriority(classification.priority());
        ticket.setCategory(classification.category());
        ticket.setSubcategory(classification.subcategory());
        ticket.setClassificationExplanation(classification.explanation());
        ticket.setClassificationConfidence(classification.confidence());
        ticket.setClassificationProvider(classification.provider());
        if (request.tags() != null) {
            ticket.getTags().addAll(request.tags());
        }
        if (classification.suggestedTags() != null) {
            ticket.getTags().addAll(classification.suggestedTags());
        }
        ticket.setStatus(TicketStatus.NEW);
        TicketStateMachine.validateTransition(TicketStatus.NEW, TicketStatus.TRIAGED);
        ticket.setStatus(TicketStatus.TRIAGED);

        SlaPolicy policy = slaService.resolvePolicy(ticket);
        slaService.applyDeadlines(ticket, policy);

        Team team = resolveTeam(ticket);
        if (team != null) {
            ticket.setAssignedTeam(team);
        }

        ticket = ticketRepository.save(ticket);
        final UUID createdTicketId = ticket.getId();

        if (team != null) {
            assignmentEngine.autoAssign(ticket, team);
            ticket = ticketRepository.findById(ticket.getId()).orElseThrow();
        }

        addSystemMessage(ticket, "Ticket created and triaged");

        auditService.log(principal.id(), "TICKET_CREATED", "Ticket", ticket.getId(), null,
                Map.of("ticketKey", ticket.getTicketKey()), "Ticket created: " + ticket.getTicketKey());
        eventPublisher.publish("TICKET_CREATED", "Ticket", ticket.getId(),
                ticket.getAssignedEngineer() != null ? ticket.getAssignedEngineer().getId() : customer.getId(),
                "Ticket created: " + ticket.getTicketKey(),
                ticket.getTitle(),
                Map.of("ticketId", ticket.getId().toString(), "ticketKey", ticket.getTicketKey()));

        List<TicketSummary> duplicates = ticketRepository.findSimilarByTitle(ticket.getTitle(), 10).stream()
                .filter(t -> !t.getId().equals(createdTicketId))
                .map(this::toSummary)
                .limit(5)
                .toList();

        List<KnowledgeService.ArticleSummary> suggestedArticles =
                knowledgeService.search(ticket.getTitle(), 5);

        CreateTicketResponse response = new CreateTicketResponse(toDetail(ticket), duplicates, suggestedArticles);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            try {
                IdempotencyRecord record = new IdempotencyRecord();
                record.setIdempotencyKey(idempotencyKey.trim());
                record.setUserId(principal.id());
                record.setScope("POST:/tickets");
                record.setResponseJson(objectMapper.writeValueAsString(response));
                idempotencyRecordRepository.save(record);
            } catch (JsonProcessingException e) {
                throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "IDEMPOTENCY_STORE_FAILED",
                        "Could not store idempotent response");
            }
        }

        return response;
    }

    @Transactional(readOnly = true)
    public PageResponse<TicketSummary> list(TicketQuery query) {
        UserPrincipal user = SecurityUtils.currentUser();
        Pageable pageable = PageRequest.of(
                Math.max(query.page(), 0),
                Math.clamp(query.size(), 1, MAX_PAGE_SIZE),
                resolveSort(query.sort()));

        Specification<Ticket> spec = Specification.where(roleScope(user));

        if (query.status() != null && !query.status().isBlank()) {
            List<TicketStatus> statuses = parseEnumCsv(query.status(), TicketStatus::valueOf, "status");
            spec = spec.and((root, q, cb) -> root.get("status").in(statuses));
        }
        if (query.priority() != null && !query.priority().isBlank()) {
            List<TicketPriority> priorities = parseEnumCsv(query.priority(), TicketPriority::valueOf, "priority");
            spec = spec.and((root, q, cb) -> root.get("priority").in(priorities));
        }
        if (query.teamId() != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("assignedTeam").get("id"), query.teamId()));
        }
        if (query.assignedTo() != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("assignedEngineer").get("id"), query.assignedTo()));
        }
        if (Boolean.TRUE.equals(query.unassigned())) {
            spec = spec.and((root, q, cb) -> cb.isNull(root.get("assignedEngineer")));
        }
        if (query.category() != null && !query.category().isBlank()) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("category"), query.category()));
        }
        if (query.slaStatus() != null && !query.slaStatus().isBlank()) {
            String slaStatus = query.slaStatus().toUpperCase();
            spec = spec.and((root, q, cb) -> cb.or(
                    cb.equal(root.get("slaFirstResponseStatus"), slaStatus),
                    cb.equal(root.get("slaResolutionStatus"), slaStatus)));
        }
        if (query.createdFrom() != null) {
            spec = spec.and((root, q, cb) ->
                    cb.greaterThanOrEqualTo(root.get("createdAt"), query.createdFrom()));
        }
        if (query.createdTo() != null) {
            spec = spec.and((root, q, cb) -> cb.lessThanOrEqualTo(root.get("createdAt"), query.createdTo()));
        }
        if (query.q() != null && !query.q().isBlank()) {
            // Case-insensitive contains across the fields an agent would scan by eye. LIKE is
            // adequate at this scale; ranked relevance lives in SearchService.
            String pattern = "%" + query.q().trim().toLowerCase() + "%";
            spec = spec.and((root, q, cb) -> cb.or(
                    cb.like(cb.lower(root.get("title")), pattern),
                    cb.like(cb.lower(root.get("description")), pattern),
                    cb.like(cb.lower(root.get("ticketKey")), pattern)));
        }

        Page<Ticket> result = ticketRepository.findAll(spec, pageable);
        return PageResponse.from(result.map(this::toSummary));
    }

    /** Whitelisted sorts: an open `sort` param would let callers order by unindexed columns. */
    private Sort resolveSort(String sort) {
        return switch (sort == null ? "" : sort) {
            case "createdAt,asc" -> Sort.by(Sort.Direction.ASC, "createdAt");
            case "priority,desc" -> Sort.by(Sort.Direction.DESC, "priority").and(SORT_NEWEST_FIRST);
            case "priority,asc" -> Sort.by(Sort.Direction.ASC, "priority").and(SORT_NEWEST_FIRST);
            case "updatedAt,desc" -> Sort.by(Sort.Direction.DESC, "updatedAt");
            case "resolutionDeadline,asc" -> Sort.by(Sort.Direction.ASC, "resolutionDeadline");
            default -> SORT_NEWEST_FIRST;
        };
    }

    private <E> List<E> parseEnumCsv(String csv, java.util.function.Function<String, E> parser, String field) {
        try {
            return Arrays.stream(csv.split(","))
                    .map(String::trim)
                    .filter(v -> !v.isEmpty())
                    .map(v -> parser.apply(v.toUpperCase()))
                    .toList();
        } catch (IllegalArgumentException e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_FILTER",
                    "Unknown " + field + " value in: " + csv);
        }
    }

    @Transactional(readOnly = true)
    public TicketDetail get(UUID id) {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        accessService.assertCanView(user, ticket);
        return toDetail(ticket);
    }

    @Transactional
    public TicketDetail transition(UUID id, TransitionRequest request) {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));

        TicketStatus target = TicketStatus.valueOf(request.targetStatus());
        if (user.role() == Role.CUSTOMER) {
            if (target != TicketStatus.IN_PROGRESS || ticket.getStatus() != TicketStatus.CLOSED) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                        "Customers may only reopen closed tickets");
            }
            if (!ticket.getCustomer().getId().equals(user.id())) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Not your ticket");
            }
        } else {
            accessService.assertCanModify(user, ticket);
        }
        if (target == TicketStatus.DUPLICATE && request.duplicateOfId() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "DUPLICATE_REF_REQUIRED",
                    "Duplicate status requires duplicateOfId");
        }
        if (target == TicketStatus.IN_PROGRESS && ticket.getStatus() == TicketStatus.CLOSED) {
            assertCanReopen(user, ticket);
            ticket.setReopenCount(ticket.getReopenCount() + 1);
        }
        TicketStateMachine.validateTransition(ticket.getStatus(), target);
        TicketStatus previous = ticket.getStatus();
        ticket.setStatus(target);

        if (target == TicketStatus.DUPLICATE) {
            Ticket canonical = ticketRepository.findById(request.duplicateOfId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Canonical ticket not found"));
            ticket.setDuplicateOf(canonical);
        }
        if (target == TicketStatus.RESOLVED) {
            ticket.setResolvedAt(Instant.now());
        }
        if (target == TicketStatus.CLOSED) {
            ticket.setClosedAt(Instant.now());
        }
        if (target == TicketStatus.IN_PROGRESS && previous == TicketStatus.CLOSED) {
            // A reopened ticket owes a fresh resolution, so it gets a fresh SLA clock.
            ticket.setResolvedAt(null);
            ticket.setClosedAt(null);
            slaService.applyDeadlines(ticket, slaService.resolvePolicy(ticket));
        }

        // Stop the SLA clock while the ball is in the customer's court, and restart it on the way
        // back, extending the deadlines by however long we waited.
        if (target == TicketStatus.WAITING_FOR_CUSTOMER) {
            slaService.pauseClock(ticket);
        } else if (previous == TicketStatus.WAITING_FOR_CUSTOMER) {
            slaService.resumeClock(ticket);
        }

        ticket = ticketRepository.save(ticket);
        addSystemMessage(ticket, "Status changed from " + previous + " to " + target);
        auditService.log(user.id(), "TICKET_TRANSITION", "Ticket", ticket.getId(),
                Map.of("status", previous.name()), Map.of("status", target.name()),
                "Transitioned to " + target);
        return toDetail(ticket);
    }

    /**
     * Updates the triage fields a support agent owns. Changing priority, category, or the customer
     * tier inputs re-derives the SLA policy, so a ticket bumped to URGENT is immediately held to the
     * urgent clock instead of keeping the one it was created under.
     */
    @Transactional
    public TicketDetail update(UUID id, UpdateTicketRequest request) {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        if (user.role() == Role.CUSTOMER) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Customers cannot edit tickets");
        }
        accessService.assertCanModify(user, ticket);
        if (ticket.getStatus() == TicketStatus.CLOSED || ticket.getStatus() == TicketStatus.DUPLICATE) {
            throw new BusinessException(HttpStatus.CONFLICT, "TICKET_IMMUTABLE",
                    "Closed and duplicate tickets cannot be edited");
        }

        Map<String, Object> before = new HashMap<>();
        Map<String, Object> after = new HashMap<>();
        boolean slaInputsChanged = false;

        if (request.priority() != null) {
            TicketPriority priority = parsePriority(request.priority());
            if (priority != ticket.getPriority()) {
                before.put("priority", ticket.getPriority().name());
                after.put("priority", priority.name());
                ticket.setPriority(priority);
                slaInputsChanged = true;
            }
        }
        if (request.category() != null && !request.category().equals(ticket.getCategory())) {
            before.put("category", ticket.getCategory());
            after.put("category", request.category());
            ticket.setCategory(htmlSanitizer.sanitizePlainText(request.category()));
            slaInputsChanged = true;
        }
        if (request.subcategory() != null) {
            ticket.setSubcategory(htmlSanitizer.sanitizePlainText(request.subcategory()));
        }
        if (request.product() != null) {
            ticket.setProduct(htmlSanitizer.sanitizePlainText(request.product()));
        }
        if (request.impact() != null) {
            ticket.setImpact(htmlSanitizer.sanitizePlainText(request.impact()));
        }
        if (request.tags() != null) {
            before.put("tags", Set.copyOf(ticket.getTags()));
            ticket.getTags().clear();
            request.tags().stream()
                    .map(htmlSanitizer::sanitizePlainText)
                    .filter(tag -> !tag.isBlank())
                    .limit(MAX_TAGS_PER_TICKET)
                    .forEach(ticket.getTags()::add);
            after.put("tags", Set.copyOf(ticket.getTags()));
        }
        if (request.teamId() != null) {
            Team team = teamRepository.findById(request.teamId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Team not found"));
            before.put("teamId", ticket.getAssignedTeam() != null ? ticket.getAssignedTeam().getId() : null);
            after.put("teamId", team.getId());
            ticket.setAssignedTeam(team);
        }

        if (slaInputsChanged) {
            slaService.recomputeDeadlines(ticket);
            after.put("resolutionDeadline", String.valueOf(ticket.getResolutionDeadline()));
        }

        ticket = ticketRepository.save(ticket);
        if (!after.isEmpty()) {
            auditService.log(user.id(), "TICKET_UPDATED", "Ticket", ticket.getId(), before, after,
                    "Ticket " + ticket.getTicketKey() + " updated: " + String.join(", ", after.keySet()));
            addSystemMessage(ticket, "Ticket updated: " + String.join(", ", after.keySet()));
        }
        return toDetail(ticket);
    }

    private TicketPriority parsePriority(String value) {
        try {
            return TicketPriority.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_PRIORITY",
                    "Unknown priority: " + value);
        }
    }

    /** Adds tags to a ticket without disturbing the ones already on it. */
    @Transactional
    public void addTags(UUID ticketId, List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "TAGS_REQUIRED", "No tags supplied");
        }
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        accessService.assertCanModify(user, ticket);
        tags.stream()
                .map(htmlSanitizer::sanitizePlainText)
                .filter(tag -> !tag.isBlank())
                .forEach(ticket.getTags()::add);
        while (ticket.getTags().size() > MAX_TAGS_PER_TICKET) {
            ticket.getTags().remove(ticket.getTags().iterator().next());
        }
        ticketRepository.save(ticket);
    }

    /**
     * Records the audit entry for a completed bulk run. Separate from the per-ticket work so the
     * orchestrator can stay outside a transaction while {@link AuditService} still gets the one it
     * requires.
     */
    @Transactional
    public void recordBulkAudit(String operation, List<UUID> ticketIds, long succeeded) {
        auditService.log(SecurityUtils.currentUserId(), "TICKET_BULK_" + operation, "Ticket",
                ticketIds.getFirst(), null,
                Map.of("requested", ticketIds.size(), "succeeded", succeeded),
                "Bulk " + operation + " on " + ticketIds.size() + " tickets");
    }

    @Transactional
    public TicketDetail mergeDuplicate(UUID id, UUID canonicalId) {
        UserPrincipal user = SecurityUtils.currentUser();
        if (user.role() == Role.CUSTOMER) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Customers cannot merge");
        }
        return transition(id, new TransitionRequest(TicketStatus.DUPLICATE.name(), canonicalId, null));
    }

    @Transactional(readOnly = true)
    public List<TicketSummary> findDuplicates(String title) {
        return ticketRepository.findSimilarByTitle(title, 10).stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional
    public void rate(UUID id, int rating, String comment) {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        if (!ticket.getCustomer().getId().equals(user.id())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Only customer can rate");
        }
        ticket.setSatisfactionRating(rating);
        ticket.setSatisfactionComment(comment);
        ticketRepository.save(ticket);
    }

    @Transactional(readOnly = true)
    public List<AssignmentHistoryDto> getAssignments(UUID ticketId) {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        accessService.assertCanView(user, ticket);
        return assignmentRepository.findByTicketIdOrderByCreatedAtDesc(ticketId).stream()
                .map(a -> new AssignmentHistoryDto(
                        a.getId(),
                        a.getEngineer().getId(),
                        a.getEngineer().getFirstName() + " " + a.getEngineer().getLastName(),
                        ticket.getAssignedTeam() != null ? ticket.getAssignedTeam().getId() : null,
                        ticket.getAssignedTeam() != null ? ticket.getAssignedTeam().getName() : null,
                        a.getExplanation() != null ? a.getExplanation() : a.getAssignmentType(),
                        a.getCreatedAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MessageDto> getMessages(UUID ticketId) {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        accessService.assertCanView(user, ticket);
        return messageRepository.findByTicketIdOrderByCreatedAtAsc(ticketId).stream()
                .filter(m -> user.role() != Role.CUSTOMER || m.getMessageType() != MessageType.INTERNAL_NOTE)
                .map(this::toMessageDto)
                .toList();
    }

    @Transactional
    public MessageDto addMessage(UUID ticketId, AddMessageRequest request) {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        accessService.assertCanView(user, ticket);

        MessageType type = MessageType.valueOf(request.messageType());
        if (type == MessageType.INTERNAL_NOTE && !accessService.canAddInternalNote(user, ticket)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Cannot add internal note");
        }
        if (type != MessageType.PUBLIC_REPLY && type != MessageType.INTERNAL_NOTE) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_TYPE", "Invalid message type");
        }

        User author = userRepository.findById(user.id()).orElseThrow();
        TicketMessage message = new TicketMessage();
        message.setTicket(ticket);
        message.setAuthor(author);
        message.setMessageType(type);
        message.setContent(htmlSanitizer.sanitize(request.content()));
        message = messageRepository.save(message);

        if (ticket.getFirstResponseAt() == null && user.role() != Role.CUSTOMER
                && type == MessageType.PUBLIC_REPLY) {
            // Only a reply the customer can actually see counts as the first response.
            Instant respondedAt = Instant.now();
            ticket.setFirstResponseAt(respondedAt);
            ticket.setSlaFirstResponseStatus(
                    ticket.getFirstResponseDeadline() != null && respondedAt.isAfter(ticket.getFirstResponseDeadline())
                            ? SlaService.BREACHED : SlaService.MET);
            ticketRepository.save(ticket);
        }

        if (user.role() == Role.CUSTOMER && ticket.getStatus() == TicketStatus.WAITING_FOR_CUSTOMER) {
            // The customer answered, so the ball is back with support: restart the SLA clock and
            // put the ticket back in the working queue.
            slaService.resumeClock(ticket);
            if (TicketStateMachine.canTransition(ticket.getStatus(), TicketStatus.IN_PROGRESS)) {
                ticket.setStatus(TicketStatus.IN_PROGRESS);
                addSystemMessage(ticket, "Customer replied; ticket returned to IN_PROGRESS");
            }
            ticketRepository.save(ticket);
        }

        MessageDto dto = toMessageDto(message);

        if (type == MessageType.PUBLIC_REPLY) {
            UUID notifyId = user.role() == Role.CUSTOMER
                    ? (ticket.getAssignedEngineer() != null ? ticket.getAssignedEngineer().getId() : null)
                    : ticket.getCustomer().getId();
            if (notifyId != null) {
                eventPublisher.publish("PUBLIC_REPLY_ADDED", "Ticket", ticket.getId(), notifyId,
                        "New reply on " + ticket.getTicketKey(),
                        htmlSanitizer.sanitizePlainText(request.content()),
                        Map.of("ticketId", ticket.getId().toString()));
            }
        } else if (type == MessageType.INTERNAL_NOTE) {
            if (ticket.getAssignedEngineer() != null) {
                eventPublisher.publish("INTERNAL_NOTE_ADDED", "Ticket", ticket.getId(),
                        ticket.getAssignedEngineer().getId(),
                        "Internal note on " + ticket.getTicketKey(),
                        "An internal note was added",
                        Map.of("ticketId", ticket.getId().toString()));
            }
        }

        return dto;
    }

    @Transactional
    public AttachmentDto uploadAttachment(UUID ticketId, MultipartFile file) throws IOException {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        accessService.assertCanView(user, ticket);

        if (file == null || file.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "No file content received");
        }
        if (file.getSize() > MAX_ATTACHMENT_BYTES) {
            throw new BusinessException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE",
                    "Attachments are limited to " + (MAX_ATTACHMENT_BYTES / (1024 * 1024)) + "MB");
        }
        String contentType = file.getContentType() != null
                ? file.getContentType().toLowerCase().split(";")[0].trim()
                : "application/octet-stream";
        if (!ALLOWED_ATTACHMENT_TYPES.contains(contentType)) {
            throw new BusinessException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_FILE_TYPE",
                    "File type not allowed: " + contentType);
        }
        if (attachmentRepository.countByTicketId(ticketId) >= MAX_ATTACHMENTS_PER_TICKET) {
            throw new BusinessException(HttpStatus.CONFLICT, "ATTACHMENT_LIMIT",
                    "A ticket may hold at most " + MAX_ATTACHMENTS_PER_TICKET + " attachments");
        }

        String displayName = safeDisplayName(file.getOriginalFilename());
        // The stored name is server-generated: the client filename never reaches the filesystem,
        // so it cannot traverse out of the ticket directory or collide with another upload.
        Path root = Path.of(properties.attachments().storagePath()).toAbsolutePath().normalize();
        Path dir = root.resolve(ticketId.toString()).normalize();
        if (!dir.startsWith(root)) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_ERROR",
                    "Resolved storage path escaped the attachment root");
        }
        Files.createDirectories(dir);
        Path target = dir.resolve(UUID.randomUUID().toString());
        file.transferTo(target);

        User uploader = userRepository.findById(user.id()).orElseThrow();
        TicketAttachment attachment = new TicketAttachment();
        attachment.setTicket(ticket);
        attachment.setFileName(displayName);
        attachment.setContentType(contentType);
        attachment.setFileSize(file.getSize());
        attachment.setStoragePath(target.toString());
        attachment.setUploadedBy(uploader);
        attachment = attachmentRepository.save(attachment);

        auditService.log(user.id(), "ATTACHMENT_UPLOADED", "Ticket", ticketId, null,
                Map.of("attachmentId", attachment.getId(), "fileName", displayName),
                "Attachment added to " + ticket.getTicketKey());

        return toAttachmentDto(attachment);
    }

    @Transactional(readOnly = true)
    public List<AttachmentDto> listAttachments(UUID ticketId) {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        accessService.assertCanView(user, ticket);
        return attachmentRepository.findByTicketId(ticketId).stream().map(this::toAttachmentDto).toList();
    }

    /** Reads an attachment back off disk, re-checking ticket access rather than trusting the id. */
    @Transactional(readOnly = true)
    public DownloadedAttachment downloadAttachment(UUID ticketId, UUID attachmentId) throws IOException {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        accessService.assertCanView(user, ticket);

        TicketAttachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Attachment not found"));
        if (!attachment.getTicket().getId().equals(ticketId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Attachment not found on this ticket");
        }

        Path root = Path.of(properties.attachments().storagePath()).toAbsolutePath().normalize();
        Path stored = Path.of(attachment.getStoragePath()).toAbsolutePath().normalize();
        if (!stored.startsWith(root) || !Files.isReadable(stored)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "FILE_MISSING",
                    "Attachment content is no longer available");
        }
        return new DownloadedAttachment(attachment.getFileName(), attachment.getContentType(),
                attachment.getFileSize(), Files.readAllBytes(stored));
    }

    @Transactional
    public void deleteAttachment(UUID ticketId, UUID attachmentId) {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        TicketAttachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Attachment not found"));
        if (!attachment.getTicket().getId().equals(ticketId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Attachment not found on this ticket");
        }
        // The uploader may remove their own file; otherwise it takes ticket-modify rights.
        if (!attachment.getUploadedBy().getId().equals(user.id())) {
            accessService.assertCanModify(user, ticket);
        }
        attachmentRepository.delete(attachment);
        try {
            Files.deleteIfExists(Path.of(attachment.getStoragePath()));
        } catch (IOException e) {
            // The row is gone, which is what callers observe; a stranded blob is a cleanup concern.
            log.warn("Could not delete attachment blob {}", attachment.getStoragePath(), e);
        }
        auditService.log(user.id(), "ATTACHMENT_DELETED", "Ticket", ticketId,
                Map.of("attachmentId", attachmentId, "fileName", attachment.getFileName()), null,
                "Attachment removed from " + ticket.getTicketKey());
    }

    /** Strips any path structure and control characters from a client-supplied filename. */
    private String safeDisplayName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "attachment";
        }
        String base = Path.of(originalFilename.replace('\\', '/')).getFileName().toString();
        String cleaned = base.replaceAll("\\p{Cntrl}", "").trim();
        if (cleaned.isEmpty() || cleaned.equals(".") || cleaned.equals("..")) {
            return "attachment";
        }
        return cleaned.length() > 255 ? cleaned.substring(0, 255) : cleaned;
    }

    private AttachmentDto toAttachmentDto(TicketAttachment a) {
        return new AttachmentDto(a.getId(), a.getFileName(), a.getContentType(), a.getFileSize(),
                a.getUploadedBy() != null ? a.getUploadedBy().getId() : null,
                a.getUploadedBy() != null
                        ? a.getUploadedBy().getFirstName() + " " + a.getUploadedBy().getLastName() : null,
                a.getCreatedAt());
    }

    private Team resolveTeam(Ticket ticket) {
        for (RoutingRule rule : routingRuleRepository.findByActiveTrueOrderByPriorityOrderAsc()) {
            if (matches(rule.getCategory(), ticket.getCategory())
                    && matches(rule.getProduct(), ticket.getProduct())
                    && matches(rule.getPriority(), ticket.getPriority().name())) {
                return rule.getTargetTeam();
            }
        }
        return teamRepository.findAll().stream().findFirst().orElse(null);
    }

    private boolean matches(String ruleValue, String ticketValue) {
        return ruleValue == null || ruleValue.equals(ticketValue);
    }

    private void assertCanReopen(UserPrincipal user, Ticket ticket) {
        if (user.role() == Role.CUSTOMER) {
            if (ticket.getClosedAt() == null || ticket.getClosedAt().plusSeconds(
                    properties.ticket().reopenWindowDays() * 86400L).isBefore(Instant.now())) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "REOPEN_DENIED", "Reopen window expired");
            }
        }
    }

    private Specification<Ticket> roleScope(UserPrincipal user) {
        return switch (user.role()) {
            case CUSTOMER -> (root, q, cb) -> cb.equal(root.get("customer").get("id"), user.id());
            case SUPPORT_ENGINEER -> (root, q, cb) -> cb.or(
                    cb.equal(root.get("assignedEngineer").get("id"), user.id()),
                    cb.isNull(root.get("assignedEngineer"))
            );
            case SUPPORT_MANAGER -> (root, q, cb) -> {
                q.distinct(true);
                return cb.conjunction();
            };
            case ADMINISTRATOR -> (root, q, cb) -> cb.conjunction();
        };
    }

    private void addSystemMessage(Ticket ticket, String content) {
        TicketMessage msg = new TicketMessage();
        msg.setTicket(ticket);
        msg.setMessageType(MessageType.SYSTEM_EVENT);
        msg.setContent(content);
        messageRepository.save(msg);
    }

    private TicketSummary toSummary(Ticket t) {
        return new TicketSummary(t.getId(), t.getTicketKey(), t.getTitle(), t.getStatus().name(),
                t.getPriority().name(), t.getCategory(),
                t.getAssignedEngineer() != null ? t.getAssignedEngineer().getId() : null,
                t.getCreatedAt(), t.getVersion());
    }

    private TicketDetail toDetail(Ticket t) {
        return new TicketDetail(toSummary(t), t.getDescription(), t.getProduct(), t.getImpact(),
                t.getFirstResponseDeadline(), t.getResolutionDeadline(), t.getFirstResponseAt(),
                t.getResolvedAt(), t.getClosedAt(), t.getClassificationExplanation(),
                t.getAssignmentExplanation(), t.getTags(), t.getSlaFirstResponseStatus(),
                t.getSlaResolutionStatus());
    }

    private MessageDto toMessageDto(TicketMessage m) {
        return new MessageDto(m.getId(), m.getMessageType().name(),
                m.getAuthor() != null ? m.getAuthor().getId() : null,
                m.getAuthor() != null ? m.getAuthor().getFirstName() + " " + m.getAuthor().getLastName() : "System",
                m.getContent(), m.getCreatedAt());
    }

    public record CreateTicketRequest(String title, String description, String product, String impact,
                                      Integer affectedUsersCount, List<String> tags, String channel) {}

    public record CreateTicketResponse(TicketDetail ticket, List<TicketSummary> duplicateCandidates,
                                       List<KnowledgeService.ArticleSummary> suggestedArticles) {}

    public record TransitionRequest(String targetStatus, UUID duplicateOfId, String reason) {}

    public record UpdateTicketRequest(String priority, String category, String subcategory,
                                      String product, String impact, List<String> tags, UUID teamId) {}

    public record BulkRequest(String operation, List<UUID> ticketIds, UUID engineerId, UUID teamId,
                             String targetStatus, String priority, List<String> tags, String reason) {}

    public record BulkOutcome(UUID ticketId, boolean success, String error) {}

    public record BulkResult(int requested, long succeeded, long failed, List<BulkOutcome> outcomes) {}

    /** Filter/sort inputs for the ticket list, kept together so the controller stays readable. */
    public record TicketQuery(String status, String priority, UUID teamId, UUID assignedTo,
                              Boolean unassigned, String category, String slaStatus, String q,
                              Instant createdFrom, Instant createdTo, String sort,
                              int page, int size) {}

    public record TicketSummary(UUID id, String ticketKey, String title, String status, String priority,
                                String category, UUID assignedEngineerId, Instant createdAt, Long version) {}

    public record TicketDetail(TicketSummary summary, String description, String product, String impact,
                               Instant firstResponseDeadline, Instant resolutionDeadline,
                               Instant firstResponseAt, Instant resolvedAt, Instant closedAt,
                               String classificationExplanation, String assignmentExplanation,
                               java.util.Set<String> tags, String slaFirstResponseStatus,
                               String slaResolutionStatus) {}

    public record AddMessageRequest(String messageType, String content) {}

    public record MessageDto(UUID id, String messageType, UUID authorId, String authorName,
                             String content, Instant createdAt) {}

    public record AttachmentDto(UUID id, String fileName, String contentType, long fileSize,
                                UUID uploadedById, String uploadedByName, Instant createdAt) {}

    public record DownloadedAttachment(String fileName, String contentType, long fileSize, byte[] content) {}

    public record AssignmentHistoryDto(UUID id, UUID assignedTo, String assignedToName,
                                       UUID teamId, String teamName, String reason, Instant createdAt) {}
}
