package com.resolveai.analytics;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class AnalyticsService {

    private final JdbcTemplate jdbcTemplate;

    public AnalyticsService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public OverviewMetrics overview(Instant from, Instant to, UUID teamId) {
        String teamFilter = teamId != null ? " AND assigned_team_id = ?" : "";
        Object[] args = teamId != null
                ? new Object[]{from, to, teamId}
                : new Object[]{from, to};

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tickets WHERE created_at BETWEEN ? AND ?" + teamFilter,
                Long.class, args);

        Long open = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tickets WHERE status NOT IN ('CLOSED','DUPLICATE') AND created_at BETWEEN ? AND ?" + teamFilter,
                Long.class, args);

        Long breached = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tickets WHERE (sla_first_response_status = 'BREACHED' OR sla_resolution_status = 'BREACHED') AND created_at BETWEEN ? AND ?" + teamFilter,
                Long.class, args);

        Instant dayStart = Instant.now().truncatedTo(ChronoUnit.DAYS);
        Object[] resolvedArgs = teamId != null
                ? new Object[]{dayStart, teamId}
                : new Object[]{dayStart};
        Long resolvedToday = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tickets WHERE resolved_at IS NOT NULL AND resolved_at >= ?" + teamFilter,
                Long.class, resolvedArgs);

        Long atRisk = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM tickets
                WHERE status NOT IN ('CLOSED','DUPLICATE','RESOLVED')
                AND (sla_first_response_status = 'AT_RISK' OR sla_resolution_status = 'AT_RISK')
                """ + (teamId != null ? " AND assigned_team_id = ?" : ""),
                Long.class,
                teamId != null ? new Object[]{teamId} : new Object[]{});

        Double avgResolutionHours = jdbcTemplate.queryForObject(
                """
                SELECT AVG(EXTRACT(EPOCH FROM (resolved_at - created_at))/3600)
                FROM tickets WHERE resolved_at IS NOT NULL AND created_at BETWEEN ? AND ?
                """ + teamFilter,
                Double.class, args);

        Double avgFirstResponseMinutes = jdbcTemplate.queryForObject(
                """
                SELECT AVG(EXTRACT(EPOCH FROM (first_response_at - created_at))/60)
                FROM tickets WHERE first_response_at IS NOT NULL AND created_at BETWEEN ? AND ?
                """ + teamFilter,
                Double.class, args);

        SlaCompliance compliance = slaCompliance(from, to);
        CsatSummary satisfaction = csat(from, to);

        return new OverviewMetrics(
                total != null ? total : 0,
                open != null ? open : 0,
                resolvedToday != null ? resolvedToday : 0,
                compliance.compliancePercent(),
                avgFirstResponseMinutes != null ? avgFirstResponseMinutes : 0.0,
                avgResolutionHours != null ? avgResolutionHours * 60.0 : 0.0,
                atRisk != null ? atRisk : 0,
                breached != null ? breached : 0,
                avgResolutionHours != null ? avgResolutionHours : 0.0,
                satisfaction.averageRating(),
                satisfaction.ratedCount()
        );
    }

    @Transactional(readOnly = true)
    public List<VolumePoint> ticketVolume(Instant from, Instant to) {
        return jdbcTemplate.query(
                """
                SELECT date_trunc('day', created_at) AS day, COUNT(*) AS count
                FROM tickets WHERE created_at BETWEEN ? AND ?
                GROUP BY day ORDER BY day
                """,
                (rs, rowNum) -> new VolumePoint(rs.getTimestamp("day").toInstant(), rs.getLong("count")),
                from, to
        );
    }

    /**
     * SLA compliance over tickets whose resolution obligation has actually come due — either they
     * were resolved, or their deadline has passed. Counting still-open, still-in-time tickets as
     * failures (as this once did) reports a compliance rate that can never reach 100%.
     */
    @Transactional(readOnly = true)
    public SlaCompliance slaCompliance(Instant from, Instant to) {
        Long total = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM tickets
                WHERE created_at BETWEEN ? AND ?
                AND status <> 'DUPLICATE'
                AND (resolved_at IS NOT NULL OR resolution_deadline < NOW())
                """,
                Long.class, from, to);
        Long compliant = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM tickets
                WHERE created_at BETWEEN ? AND ?
                AND status <> 'DUPLICATE'
                AND (resolved_at IS NOT NULL OR resolution_deadline < NOW())
                AND sla_resolution_status <> 'BREACHED'
                """,
                Long.class, from, to);
        double pct = total != null && total > 0 && compliant != null
                ? (double) compliant / total * 100 : 100.0;
        return new SlaCompliance(pct, total != null ? total : 0, compliant != null ? compliant : 0);
    }

    /**
     * Customer-satisfaction summary. {@code responseRate} is over resolved/closed tickets, since
     * only those can reasonably have been rated.
     */
    @Transactional(readOnly = true)
    public CsatSummary csat(Instant from, Instant to) {
        return jdbcTemplate.queryForObject(
                """
                SELECT
                    COALESCE(AVG(satisfaction_rating) FILTER (WHERE satisfaction_rating IS NOT NULL), 0) AS avg_rating,
                    COUNT(*) FILTER (WHERE satisfaction_rating IS NOT NULL) AS rated,
                    COUNT(*) FILTER (WHERE status IN ('RESOLVED','CLOSED')) AS resolvable,
                    COUNT(*) FILTER (WHERE satisfaction_rating >= 4) AS promoters,
                    COUNT(*) FILTER (WHERE satisfaction_rating <= 2) AS detractors
                FROM tickets
                WHERE created_at BETWEEN ? AND ?
                """,
                (rs, rowNum) -> {
                    long rated = rs.getLong("rated");
                    long resolvable = rs.getLong("resolvable");
                    return new CsatSummary(
                            rs.getDouble("avg_rating"),
                            rated,
                            resolvable > 0 ? (double) rated / resolvable * 100 : 0.0,
                            rs.getLong("promoters"),
                            rs.getLong("detractors"));
                },
                from, to);
    }

    /** Per-engineer throughput, timeliness, and satisfaction over the window. */
    @Transactional(readOnly = true)
    public List<EngineerPerformance> engineerPerformance(Instant from, Instant to) {
        return jdbcTemplate.query(
                """
                SELECT u.id,
                       u.first_name || ' ' || u.last_name AS name,
                       u.email,
                       COUNT(t.id) AS assigned,
                       COUNT(t.id) FILTER (WHERE t.status IN ('RESOLVED','CLOSED')) AS resolved,
                       COUNT(t.id) FILTER (WHERE t.sla_resolution_status = 'BREACHED') AS breached,
                       COALESCE(AVG(EXTRACT(EPOCH FROM (t.resolved_at - t.created_at))/3600)
                                FILTER (WHERE t.resolved_at IS NOT NULL), 0) AS avg_resolution_hours,
                       COALESCE(AVG(t.satisfaction_rating) FILTER (WHERE t.satisfaction_rating IS NOT NULL), 0)
                                AS avg_rating
                FROM users u
                LEFT JOIN tickets t
                       ON t.assigned_engineer_id = u.id
                      AND t.created_at BETWEEN ? AND ?
                WHERE u.role = 'SUPPORT_ENGINEER' AND u.active = TRUE
                GROUP BY u.id, name, u.email
                ORDER BY resolved DESC, assigned DESC
                """,
                (rs, rowNum) -> {
                    long assigned = rs.getLong("assigned");
                    long breached = rs.getLong("breached");
                    return new EngineerPerformance(
                            UUID.fromString(rs.getString("id")),
                            rs.getString("name"),
                            rs.getString("email"),
                            assigned,
                            rs.getLong("resolved"),
                            breached,
                            assigned > 0 ? (double) (assigned - breached) / assigned * 100 : 100.0,
                            rs.getDouble("avg_resolution_hours"),
                            rs.getDouble("avg_rating"));
                },
                from, to);
    }

    /** Daily created vs resolved counts — the shape managers actually plot. */
    @Transactional(readOnly = true)
    public List<TrendPoint> resolutionTrend(Instant from, Instant to) {
        return jdbcTemplate.query(
                """
                WITH days AS (
                    SELECT generate_series(date_trunc('day', ?::timestamptz),
                                           date_trunc('day', ?::timestamptz),
                                           interval '1 day') AS day
                )
                SELECT d.day,
                       (SELECT COUNT(*) FROM tickets t
                         WHERE date_trunc('day', t.created_at) = d.day) AS created,
                       (SELECT COUNT(*) FROM tickets t
                         WHERE date_trunc('day', t.resolved_at) = d.day) AS resolved,
                       (SELECT COUNT(*) FROM tickets t
                         WHERE date_trunc('day', t.created_at) = d.day
                           AND t.sla_resolution_status = 'BREACHED') AS breached
                FROM days d
                ORDER BY d.day
                """,
                (rs, rowNum) -> new TrendPoint(
                        rs.getTimestamp("day").toInstant(),
                        rs.getLong("created"),
                        rs.getLong("resolved"),
                        rs.getLong("breached")),
                from, to);
    }

    /** Category breakdown with the SLA and satisfaction context that makes it actionable. */
    @Transactional(readOnly = true)
    public List<CategoryBreakdown> categoryBreakdown(Instant from, Instant to) {
        return jdbcTemplate.query(
                """
                SELECT COALESCE(category, 'Uncategorized') AS category,
                       COUNT(*) AS total,
                       COUNT(*) FILTER (WHERE status IN ('RESOLVED','CLOSED')) AS resolved,
                       COUNT(*) FILTER (WHERE sla_resolution_status = 'BREACHED') AS breached,
                       COALESCE(AVG(EXTRACT(EPOCH FROM (resolved_at - created_at))/3600)
                                FILTER (WHERE resolved_at IS NOT NULL), 0) AS avg_resolution_hours
                FROM tickets
                WHERE created_at BETWEEN ? AND ?
                GROUP BY COALESCE(category, 'Uncategorized')
                ORDER BY total DESC
                LIMIT 20
                """,
                (rs, rowNum) -> new CategoryBreakdown(
                        rs.getString("category"),
                        rs.getLong("total"),
                        rs.getLong("resolved"),
                        rs.getLong("breached"),
                        rs.getDouble("avg_resolution_hours")),
                from, to);
    }

    /** Flat ticket rows for CSV export. Capped so an export cannot pull the whole table. */
    @Transactional(readOnly = true)
    public List<ExportRow> exportTickets(Instant from, Instant to, int limit) {
        return jdbcTemplate.query(
                """
                SELECT t.ticket_key, t.title, t.status, t.priority,
                       COALESCE(t.category, '') AS category,
                       COALESCE(tm.name, '') AS team,
                       COALESCE(e.first_name || ' ' || e.last_name, '') AS engineer,
                       t.created_at, t.first_response_at, t.resolved_at,
                       t.sla_first_response_status, t.sla_resolution_status,
                       t.satisfaction_rating
                FROM tickets t
                LEFT JOIN users e ON e.id = t.assigned_engineer_id
                LEFT JOIN teams tm ON tm.id = t.assigned_team_id
                WHERE t.created_at BETWEEN ? AND ?
                ORDER BY t.created_at DESC
                LIMIT ?
                """,
                (rs, rowNum) -> new ExportRow(
                        rs.getString("ticket_key"), rs.getString("title"), rs.getString("status"),
                        rs.getString("priority"), rs.getString("category"), rs.getString("team"),
                        rs.getString("engineer"),
                        rs.getTimestamp("created_at") != null ? rs.getTimestamp("created_at").toInstant() : null,
                        rs.getTimestamp("first_response_at") != null ? rs.getTimestamp("first_response_at").toInstant() : null,
                        rs.getTimestamp("resolved_at") != null ? rs.getTimestamp("resolved_at").toInstant() : null,
                        rs.getString("sla_first_response_status"), rs.getString("sla_resolution_status"),
                        rs.getObject("satisfaction_rating") != null ? rs.getInt("satisfaction_rating") : null),
                from, to, limit);
    }

    @Transactional(readOnly = true)
    public List<EngineerWorkload> engineerWorkload() {
        return jdbcTemplate.query(
                """
                SELECT u.id, u.email, u.max_concurrent_tickets,
                       COUNT(t.id) FILTER (WHERE t.status IN ('ASSIGNED','IN_PROGRESS','WAITING_FOR_CUSTOMER','WAITING_FOR_INTERNAL_TEAM','ESCALATED')) AS active
                FROM users u
                LEFT JOIN tickets t ON t.assigned_engineer_id = u.id
                WHERE u.role = 'SUPPORT_ENGINEER'
                GROUP BY u.id, u.email, u.max_concurrent_tickets
                ORDER BY active DESC
                """,
                (rs, rowNum) -> new EngineerWorkload(
                        UUID.fromString(rs.getString("id")),
                        rs.getString("email"),
                        rs.getLong("active"),
                        rs.getInt("max_concurrent_tickets")
                )
        );
    }

    @Transactional(readOnly = true)
    public List<CategoryCount> topCategories(Instant from, Instant to) {
        return jdbcTemplate.query(
                """
                SELECT category, COUNT(*) AS count FROM tickets
                WHERE created_at BETWEEN ? AND ? AND category IS NOT NULL
                GROUP BY category ORDER BY count DESC LIMIT 10
                """,
                (rs, rowNum) -> new CategoryCount(rs.getString("category"), rs.getLong("count")),
                from, to
        );
    }

    /**
     * Fields align with dashboard AnalyticsOverview; avgResolutionHours kept for API consumers.
     */
    public record OverviewMetrics(
            long totalTickets,
            long openTickets,
            long resolvedToday,
            double slaCompliancePercent,
            double avgFirstResponseMinutes,
            double avgResolutionMinutes,
            long atRiskCount,
            long breachedCount,
            double avgResolutionHours,
            double avgSatisfaction,
            long satisfactionResponses
    ) {}

    public record VolumePoint(Instant date, long count) {}

    public record SlaCompliance(double compliancePercent, long total, long compliant) {}

    public record EngineerWorkload(UUID engineerId, String email, long activeTickets, int maxCapacity) {}

    public record CategoryCount(String category, long count) {}

    public record CsatSummary(double averageRating, long ratedCount, double responseRatePercent,
                              long promoters, long detractors) {}

    public record EngineerPerformance(UUID engineerId, String name, String email,
                                      long assigned, long resolved, long breached,
                                      double slaCompliancePercent, double avgResolutionHours,
                                      double avgSatisfaction) {}

    public record TrendPoint(Instant date, long created, long resolved, long breached) {}

    public record CategoryBreakdown(String category, long total, long resolved, long breached,
                                    double avgResolutionHours) {}

    public record ExportRow(String ticketKey, String title, String status, String priority,
                            String category, String team, String engineer,
                            Instant createdAt, Instant firstResponseAt, Instant resolvedAt,
                            String slaFirstResponseStatus, String slaResolutionStatus,
                            Integer satisfactionRating) {}
}
