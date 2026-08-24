package com.example.demo.service;

import com.example.demo.dto.NameCountResponse;
import com.example.demo.dto.ResolutionAnalyticsResponse;
import com.example.demo.dto.SlaAnalyticsResponse;
import com.example.demo.dto.TechnicianWorkloadResponse;
import com.example.demo.dto.TicketTrendPointResponse;
import com.example.demo.model.enums.TrendGranularity;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.repository.UserRepository;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.aggregation.ArithmeticOperators;
import org.springframework.data.mongodb.core.aggregation.DateOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central analytics engine for Phase 9. Every method here works exclusively through MongoDB
 * aggregation pipelines (never findAll()+loop) so it stays efficient as ticket volume grows -
 * see the compound indexes added to {@link com.example.demo.model.Ticket} for the two access
 * patterns these pipelines rely on ({@code departmentId}+{@code createdAt} for Supervisor-scoped
 * calls, {@code createdAt}+{@code status} for Admin's system-wide calls).
 *
 * Every method takes an optional {@code departmentId}: {@code null} means system-wide (Admin);
 * a specific id scopes every result to that department (Supervisor). The department id is never
 * accepted from client input here - callers (the JSF beans) are responsible for resolving it from
 * the authenticated user for Supervisor-scoped calls, exactly like the rest of this codebase's
 * existing department-scoping pattern in SupervisorTicketService.
 */
@Service
public class AnalyticsService {

    private final MongoTemplate mongoTemplate;
    private final UserRepository userRepository;

    public AnalyticsService(MongoTemplate mongoTemplate, UserRepository userRepository) {
        this.mongoTemplate = mongoTemplate;
        this.userRepository = userRepository;
    }

    // ------------------------------------------------------------------------------------
    // Distribution charts (status / priority / category / department)
    // ------------------------------------------------------------------------------------

    public List<NameCountResponse> statusDistribution(String departmentId, Instant from, Instant to) {
        return distribution("status", departmentId, from, to);
    }

    public List<NameCountResponse> priorityDistribution(String departmentId, Instant from, Instant to) {
        return distribution("priority", departmentId, from, to);
    }

    // Grouped on the denormalized categoryName captured at ticket-creation time (Phase 7 dynamic
    // master-data pattern), so a brand-new company-defined category shows up automatically the
    // moment a ticket using it exists - nothing here ever hardcodes category names.
    public List<NameCountResponse> categoryDistribution(String departmentId, Instant from, Instant to) {
        return distribution("categoryName", departmentId, from, to);
    }

    // Admin-only by construction: this groups BY department, so scoping it to one department
    // would make the chart meaningless. Supervisor beans never call this.
    public List<NameCountResponse> departmentDistribution(Instant from, Instant to) {
        return distribution("departmentName", null, from, to);
    }

    private List<NameCountResponse> distribution(String field, String departmentId, Instant from, Instant to) {
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(buildScopeCriteria(departmentId, from, to)),
                Aggregation.group(field).count().as("count"),
                Aggregation.sort(Sort.Direction.DESC, "count")
        );
        AggregationResults<Document> results = mongoTemplate.aggregate(aggregation, "tickets", Document.class);

        List<NameCountResponse> buckets = new ArrayList<>();
        for (Document doc : results.getMappedResults()) {
            Object rawName = doc.get("_id");
            String name = rawName == null ? "Unspecified" : rawName.toString();
            buckets.add(new NameCountResponse(name, ((Number) doc.get("count")).longValue()));
        }
        return buckets;
    }

    // ------------------------------------------------------------------------------------
    // SLA analytics
    // ------------------------------------------------------------------------------------

    public SlaAnalyticsResponse slaAnalytics(String departmentId, Instant from, Instant to) {
        return computeSlaAnalytics(buildScopeCriteria(departmentId, from, to));
    }

    /** Scoped to one user's own tickets - backs the User dashboard's "My SLA" summary (Step 13). */
    public SlaAnalyticsResponse userSlaAnalytics(String userId) {
        return computeSlaAnalytics(Criteria.where("userId").is(userId));
    }

    private SlaAnalyticsResponse computeSlaAnalytics(Criteria criteria) {
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(criteria),
                Aggregation.group("slaStatus").count().as("count")
        );
        AggregationResults<Document> results = mongoTemplate.aggregate(aggregation, "tickets", Document.class);

        Map<String, Long> counts = new HashMap<>();
        for (Document doc : results.getMappedResults()) {
            Object rawStatus = doc.get("_id");
            if (rawStatus != null) {
                counts.put(rawStatus.toString(), ((Number) doc.get("count")).longValue());
            }
        }

        long withinSla = counts.getOrDefault("WITHIN_SLA", 0L);
        long atRisk = counts.getOrDefault("AT_RISK", 0L);
        long breached = counts.getOrDefault("BREACHED", 0L);
        long completedWithinSla = counts.getOrDefault("COMPLETED_WITHIN_SLA", 0L);
        long completedAfterBreach = counts.getOrDefault("COMPLETED_AFTER_BREACH", 0L);

        long totalCompleted = completedWithinSla + completedAfterBreach;
        Double compliancePercent = totalCompleted == 0 ? null : (completedWithinSla * 100.0 / totalCompleted);

        return new SlaAnalyticsResponse(withinSla, atRisk, breached, completedWithinSla, completedAfterBreach,
                compliancePercent);
    }

    // ------------------------------------------------------------------------------------
    // Resolution-time analytics
    // ------------------------------------------------------------------------------------

    /**
     * Timing stats (avg/fastest/longest) are computed over every ticket that has ever had a
     * {@code resolvedAt} set within scope, regardless of its CURRENT status - a ticket that was
     * resolved and later reopened still reflects a real, historical resolution-time data point.
     * {@code totalResolved}/{@code totalClosed} are separate, current-status counts.
     */
    public ResolutionAnalyticsResponse resolutionAnalytics(String departmentId, Instant from, Instant to) {
        Criteria scope = buildScopeCriteria(departmentId, from, to);
        Criteria timedCriteria = new Criteria().andOperator(scope, Criteria.where("resolvedAt").ne(null));

        Aggregation timingAggregation = Aggregation.newAggregation(
                Aggregation.match(timedCriteria),
                Aggregation.project()
                        .and(ArithmeticOperators.Subtract.valueOf("resolvedAt").subtract("createdAt"))
                        .as("resolutionMillis"),
                Aggregation.group()
                        .avg("resolutionMillis").as("avgMillis")
                        .min("resolutionMillis").as("minMillis")
                        .max("resolutionMillis").as("maxMillis")
                        .count().as("sampleSize")
        );
        AggregationResults<Document> timingResults = mongoTemplate.aggregate(timingAggregation, "tickets", Document.class);
        Document timing = timingResults.getUniqueMappedResult();

        long sampleSize = timing == null ? 0L : ((Number) timing.get("sampleSize")).longValue();
        Double averageMinutes = null;
        Long fastestMinutes = null;
        Long longestMinutes = null;
        if (sampleSize > 0) {
            averageMinutes = ((Number) timing.get("avgMillis")).doubleValue() / 60_000.0;
            fastestMinutes = ((Number) timing.get("minMillis")).longValue() / 60_000L;
            longestMinutes = ((Number) timing.get("maxMillis")).longValue() / 60_000L;
        }

        long totalResolved = countByStatus(scope, TicketStatus.RESOLVED);
        long totalClosed = countByStatus(scope, TicketStatus.CLOSED);

        return new ResolutionAnalyticsResponse(sampleSize, averageMinutes, fastestMinutes, longestMinutes,
                totalResolved, totalClosed);
    }

    private long countByStatus(Criteria scope, TicketStatus status) {
        Criteria criteria = new Criteria().andOperator(scope, Criteria.where("status").is(status));
        return mongoTemplate.count(Query.query(criteria), "tickets");
    }

    // ------------------------------------------------------------------------------------
    // Technician workload
    // ------------------------------------------------------------------------------------

    /**
     * {@code departmentId} null = system-wide (Admin); a specific id = one department's
     * technicians only (Supervisor). "Open" = currently assigned/in-progress/waiting/reopened -
     * i.e. work still on the technician's plate right now, distinct from their historical
     * resolved count.
     */
    public List<TechnicianWorkloadResponse> technicianWorkload(String departmentId) {
        List<Criteria> clauses = new ArrayList<>();
        clauses.add(Criteria.where("assignedTechnicianId").ne(null));
        if (StringUtils.hasText(departmentId)) {
            clauses.add(Criteria.where("departmentId").is(departmentId));
        }
        Criteria criteria = new Criteria().andOperator(clauses.toArray(new Criteria[0]));

        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(criteria),
                Aggregation.group("assignedTechnicianId", "status").count().as("count")
        );
        AggregationResults<Document> results = mongoTemplate.aggregate(aggregation, "tickets", Document.class);

        Map<String, Map<String, Long>> perTechnician = new LinkedHashMap<>();
        for (Document doc : results.getMappedResults()) {
            Document id = (Document) doc.get("_id");
            String technicianId = id.getString("assignedTechnicianId");
            String status = id.getString("status");
            long count = ((Number) doc.get("count")).longValue();
            perTechnician.computeIfAbsent(technicianId, key -> new HashMap<>()).put(status, count);
        }

        List<TechnicianWorkloadResponse> workload = new ArrayList<>();
        for (Map.Entry<String, Map<String, Long>> entry : perTechnician.entrySet()) {
            String technicianId = entry.getKey();
            Map<String, Long> counts = entry.getValue();

            long assigned = counts.getOrDefault(TicketStatus.ASSIGNED.name(), 0L);
            long inProgress = counts.getOrDefault(TicketStatus.IN_PROGRESS.name(), 0L)
                    + counts.getOrDefault(TicketStatus.WAITING_FOR_USER.name(), 0L)
                    + counts.getOrDefault(TicketStatus.REOPENED.name(), 0L);
            long resolved = counts.getOrDefault(TicketStatus.RESOLVED.name(), 0L)
                    + counts.getOrDefault(TicketStatus.CLOSED.name(), 0L);
            long open = assigned + inProgress;

            String name = userRepository.findById(technicianId).map(user -> user.getName()).orElse("Unknown");
            workload.add(new TechnicianWorkloadResponse(technicianId, name, assigned, inProgress, resolved, open));
        }

        workload.sort((a, b) -> Long.compare(b.getOpen(), a.getOpen()));
        return workload;
    }

    // ------------------------------------------------------------------------------------
    // Time-based ticket trends
    // ------------------------------------------------------------------------------------

    public List<TicketTrendPointResponse> ticketTrends(String departmentId, Instant from, Instant to,
                                                          TrendGranularity granularity) {
        String format = switch (granularity) {
            case DAILY -> "%Y-%m-%d";
            case WEEKLY -> "%G-W%V";
            case MONTHLY -> "%Y-%m";
        };

        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(buildScopeCriteria(departmentId, from, to)),
                Aggregation.project()
                        .and(DateOperators.DateToString.dateOf("createdAt").toString(format))
                        .as("dateBucket"),
                Aggregation.group("dateBucket").count().as("count"),
                Aggregation.sort(Sort.Direction.ASC, "_id")
        );
        AggregationResults<Document> results = mongoTemplate.aggregate(aggregation, "tickets", Document.class);

        List<TicketTrendPointResponse> points = new ArrayList<>();
        for (Document doc : results.getMappedResults()) {
            points.add(new TicketTrendPointResponse(doc.getString("_id"), ((Number) doc.get("count")).longValue()));
        }
        return points;
    }

    // ------------------------------------------------------------------------------------

    private Criteria buildScopeCriteria(String departmentId, Instant from, Instant to) {
        List<Criteria> clauses = new ArrayList<>();
        if (StringUtils.hasText(departmentId)) {
            clauses.add(Criteria.where("departmentId").is(departmentId));
        }
        if (from != null || to != null) {
            Criteria dateCriteria = Criteria.where("createdAt");
            if (from != null) {
                dateCriteria = dateCriteria.gte(from);
            }
            if (to != null) {
                dateCriteria = dateCriteria.lte(to);
            }
            clauses.add(dateCriteria);
        }
        return clauses.isEmpty() ? new Criteria() : new Criteria().andOperator(clauses.toArray(new Criteria[0]));
    }
}
