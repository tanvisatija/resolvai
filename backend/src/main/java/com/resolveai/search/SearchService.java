package com.resolveai.search;

import com.resolveai.common.Role;
import com.resolveai.common.SecurityUtils;
import com.resolveai.knowledge.KnowledgeArticleRepository;
import com.resolveai.knowledge.KnowledgeService;
import com.resolveai.ticket.TicketRepository;
import com.resolveai.ticket.TicketService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
public class SearchService {

    private final JdbcTemplate jdbcTemplate;
    private final TicketRepository ticketRepository;
    private final KnowledgeArticleRepository articleRepository;
    private final KnowledgeService knowledgeService;

    public SearchService(JdbcTemplate jdbcTemplate,
                         TicketRepository ticketRepository,
                         KnowledgeArticleRepository articleRepository,
                         KnowledgeService knowledgeService) {
        this.jdbcTemplate = jdbcTemplate;
        this.ticketRepository = ticketRepository;
        this.articleRepository = articleRepository;
        this.knowledgeService = knowledgeService;
    }

    @Transactional(readOnly = true)
    public SearchResponse search(String query, String types, int page, int size) {
        List<String> typeList = types != null
                ? Arrays.asList(types.split(","))
                : List.of("tickets", "articles");

        List<SearchHit> hits = new ArrayList<>();
        Role role = SecurityUtils.currentRole();
        UUID userId = SecurityUtils.currentUserId();

        if (typeList.contains("tickets")) {
            hits.addAll(searchTickets(query, role, userId));
        }
        if (typeList.contains("articles")) {
            hits.addAll(knowledgeService.search(query, size).stream()
                    .map(a -> new SearchHit("article", a.id().toString(), a.title(), a.summary(), 0.0))
                    .toList());
        }

        int from = page * size;
        int to = Math.min(from + size, hits.size());
        List<SearchHit> pageContent = from < hits.size() ? hits.subList(from, to) : List.of();

        return new SearchResponse(pageContent, page, size, hits.size());
    }

    @Transactional(readOnly = true)
    public List<TicketService.TicketSummary> findDuplicates(String title) {
        return ticketRepository.findSimilarByTitle(title, 10).stream()
                .map(t -> new TicketService.TicketSummary(
                        t.getId(), t.getTicketKey(), t.getTitle(), t.getStatus().name(),
                        t.getPriority().name(), t.getCategory(),
                        t.getAssignedEngineer() != null ? t.getAssignedEngineer().getId() : null,
                        t.getCreatedAt(), t.getVersion()))
                .toList();
    }

    private List<SearchHit> searchTickets(String query, Role role, UUID userId) {
        String sql = """
                SELECT t.id, t.ticket_key, t.title, t.description,
                       ts_rank(t.search_vector, plainto_tsquery('english', ?)) AS rank
                FROM tickets t
                WHERE (t.search_vector @@ plainto_tsquery('english', ?)
                   OR similarity(t.title, ?) > 0.2)
                """;
        String roleFilter = switch (role) {
            case CUSTOMER -> " AND t.customer_id = ?";
            case SUPPORT_ENGINEER -> " AND (t.assigned_engineer_id = ? OR t.assigned_engineer_id IS NULL)";
            default -> "";
        };
        sql += roleFilter + " ORDER BY rank DESC LIMIT 20";

        return jdbcTemplate.query(
                sql,
                ps -> {
                    ps.setString(1, query);
                    ps.setString(2, query);
                    ps.setString(3, query);
                    if (!roleFilter.isEmpty()) {
                        ps.setObject(4, userId);
                    }
                },
                (rs, rowNum) -> new SearchHit(
                        "ticket",
                        rs.getString("id"),
                        rs.getString("title"),
                        rs.getString("ticket_key"),
                        rs.getDouble("rank")
                )
        );
    }

    public record SearchHit(String type, String id, String title, String snippet, double score) {}

    public record SearchResponse(List<SearchHit> content, int page, int size, long totalElements) {}
}
