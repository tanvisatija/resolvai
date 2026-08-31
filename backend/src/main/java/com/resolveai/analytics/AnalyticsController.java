package com.resolveai.analytics;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/analytics")
@PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
public class AnalyticsController {

    /** Upper bound on a CSV export so one request cannot stream the whole ticket table. */
    private static final int MAX_EXPORT_ROWS = 10_000;

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/overview")
    public AnalyticsService.OverviewMetrics overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) UUID teamId) {
        return analyticsService.overview(defaultFrom(from), defaultTo(to), teamId);
    }

    @GetMapping("/tickets/volume")
    public List<AnalyticsService.VolumePoint> volume(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return analyticsService.ticketVolume(defaultFrom(from), defaultTo(to));
    }

    @GetMapping("/tickets/trend")
    public List<AnalyticsService.TrendPoint> trend(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return analyticsService.resolutionTrend(defaultFrom(from), defaultTo(to));
    }

    @GetMapping("/sla/compliance")
    public AnalyticsService.SlaCompliance slaCompliance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return analyticsService.slaCompliance(defaultFrom(from), defaultTo(to));
    }

    @GetMapping("/csat")
    public AnalyticsService.CsatSummary csat(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return analyticsService.csat(defaultFrom(from), defaultTo(to));
    }

    @GetMapping("/engineers/workload")
    public List<AnalyticsService.EngineerWorkload> workload() {
        return analyticsService.engineerWorkload();
    }

    @GetMapping("/engineers/performance")
    public List<AnalyticsService.EngineerPerformance> performance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return analyticsService.engineerPerformance(defaultFrom(from), defaultTo(to));
    }

    @GetMapping("/categories")
    public List<AnalyticsService.CategoryCount> categories(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return analyticsService.topCategories(defaultFrom(from), defaultTo(to));
    }

    @GetMapping("/categories/breakdown")
    public List<AnalyticsService.CategoryBreakdown> categoryBreakdown(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return analyticsService.categoryBreakdown(defaultFrom(from), defaultTo(to));
    }

    /** Ticket export for offline reporting. */
    @GetMapping(value = "/export/tickets", produces = "text/csv")
    public ResponseEntity<String> exportTickets(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        List<AnalyticsService.ExportRow> rows =
                analyticsService.exportTickets(defaultFrom(from), defaultTo(to), MAX_EXPORT_ROWS);

        StringBuilder csv = new StringBuilder(
                "ticket_key,title,status,priority,category,team,engineer,created_at,"
                        + "first_response_at,resolved_at,sla_first_response,sla_resolution,satisfaction\n");
        for (AnalyticsService.ExportRow row : rows) {
            csv.append(csvCell(row.ticketKey())).append(',')
                    .append(csvCell(row.title())).append(',')
                    .append(csvCell(row.status())).append(',')
                    .append(csvCell(row.priority())).append(',')
                    .append(csvCell(row.category())).append(',')
                    .append(csvCell(row.team())).append(',')
                    .append(csvCell(row.engineer())).append(',')
                    .append(csvCell(row.createdAt())).append(',')
                    .append(csvCell(row.firstResponseAt())).append(',')
                    .append(csvCell(row.resolvedAt())).append(',')
                    .append(csvCell(row.slaFirstResponseStatus())).append(',')
                    .append(csvCell(row.slaResolutionStatus())).append(',')
                    .append(csvCell(row.satisfactionRating())).append('\n');
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"resolveai-tickets.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv.toString());
    }

    /**
     * Quotes a CSV cell. A leading {@code =}, {@code +}, {@code -}, or {@code @} is prefixed with a
     * quote so spreadsheet software treats customer-supplied text as data, not as a formula.
     */
    private static String csvCell(Object value) {
        if (value == null) {
            return "";
        }
        String text = value.toString();
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return '"' + text.replace("\"", "\"\"") + '"';
    }

    private static Instant defaultFrom(Instant from) {
        return from != null ? from : Instant.now().minus(30, ChronoUnit.DAYS);
    }

    private static Instant defaultTo(Instant to) {
        return to != null ? to : Instant.now();
    }
}
