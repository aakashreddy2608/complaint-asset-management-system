package com.example.demo.service;

import com.example.demo.dto.AdminDashboardResponse;
import com.example.demo.model.Ticket;
import com.example.demo.model.enums.Role;
import com.example.demo.model.enums.SlaStatus;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.model.enums.AssetStatus;
import com.example.demo.repository.AssetRepository;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.TicketRepository;
import com.example.demo.repository.UserRepository;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * System-wide operational statistics for the Admin dashboard. Status counts come from a MongoDB
 * aggregation (not findAll()+filter). SLA at-risk/breached counts are computed over the
 * organization's currently OPEN tickets only (bounded by status, not the full historical
 * collection) - the same documented tradeoff already accepted for the Supervisor dashboard in
 * Phase 6; a true multi-tenant scale would want a proper aggregation pipeline or scheduled job.
 */
@Service
public class AdminDashboardService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final AssetRepository assetRepository;
    private final TicketRepository ticketRepository;
    private final MongoTemplate mongoTemplate;
    private final SlaService slaService;

    public AdminDashboardService(UserRepository userRepository, DepartmentRepository departmentRepository,
                                  AssetRepository assetRepository, TicketRepository ticketRepository,
                                  MongoTemplate mongoTemplate, SlaService slaService) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.assetRepository = assetRepository;
        this.ticketRepository = ticketRepository;
        this.mongoTemplate = mongoTemplate;
        this.slaService = slaService;
    }

    public AdminDashboardResponse getStatistics() {
        long totalUsers = userRepository.count();
        long activeUsers = userRepository.findAll().stream().filter(user -> user.isActive()).count();
        long totalSupervisors = userRepository.findByRole(Role.SUPERVISOR).size();
        long totalTechnicians = userRepository.findByRole(Role.TECHNICIAN).size();
        long totalDepartments = departmentRepository.count();
        long totalAssets = assetRepository.count();
        long activeAssets = mongoTemplate.count(
                Query.query(Criteria.where("currentStatus").is(AssetStatus.ACTIVE)), "assets");

        Aggregation aggregation = Aggregation.newAggregation(Aggregation.group("status").count().as("count"));
        AggregationResults<Document> results = mongoTemplate.aggregate(aggregation, "tickets", Document.class);
        Map<String, Long> countsByStatus = new HashMap<>();
        for (Document doc : results.getMappedResults()) {
            countsByStatus.put(doc.getString("_id"), ((Number) doc.get("count")).longValue());
        }

        long totalTickets = countsByStatus.values().stream().mapToLong(value -> value.longValue()).sum();
        long open = countsByStatus.getOrDefault(TicketStatus.NEW.name(), 0L)
                + countsByStatus.getOrDefault(TicketStatus.ASSIGNED.name(), 0L);
        long inProgress = countsByStatus.getOrDefault(TicketStatus.IN_PROGRESS.name(), 0L);
        long waitingForUser = countsByStatus.getOrDefault(TicketStatus.WAITING_FOR_USER.name(), 0L);
        long resolved = countsByStatus.getOrDefault(TicketStatus.RESOLVED.name(), 0L);
        long closed = countsByStatus.getOrDefault(TicketStatus.CLOSED.name(), 0L);
        long reopened = countsByStatus.getOrDefault(TicketStatus.REOPENED.name(), 0L);

        List<Ticket> allOpen = new java.util.ArrayList<>();
        for (TicketStatus status : SlaService.OPEN_STATUSES) {
            allOpen.addAll(ticketRepository.findByStatus(status));
        }

        Instant now = Instant.now();
        long slaAtRisk = 0;
        long slaBreached = 0;
        for (Ticket ticket : allOpen) {
            SlaStatus computed = slaService.calculateStatus(ticket, now);
            if (computed == SlaStatus.AT_RISK) {
                slaAtRisk++;
            } else if (computed == SlaStatus.BREACHED) {
                slaBreached++;
            }
        }

        return new AdminDashboardResponse(totalUsers, activeUsers, totalSupervisors, totalTechnicians,
                totalDepartments, totalAssets, activeAssets, totalTickets, open, inProgress, waitingForUser,
                resolved, closed, reopened, slaAtRisk, slaBreached);
    }
}
