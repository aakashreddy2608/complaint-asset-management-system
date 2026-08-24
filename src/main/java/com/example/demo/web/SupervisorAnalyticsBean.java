package com.example.demo.web;

import com.example.demo.dto.NameCountResponse;
import com.example.demo.dto.ResolutionAnalyticsResponse;
import com.example.demo.dto.SlaAnalyticsResponse;
import com.example.demo.dto.TechnicianWorkloadResponse;
import com.example.demo.dto.TicketTrendPointResponse;
import com.example.demo.model.User;
import com.example.demo.model.enums.TrendGranularity;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.AnalyticsService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Supervisor's department-scoped analytics (Phase 9). {@code departmentId} is resolved exactly
 * once here, from the authenticated supervisor's own User document via the security context -
 * never from a client-supplied parameter, form field, or URL segment - so every
 * {@link AnalyticsService} call in this bean is structurally confined to the supervisor's own
 * department, matching the same server-side scoping already enforced in
 * {@link com.example.demo.service.SupervisorTicketService}. There is no department-distribution
 * chart here (unlike Admin's) since grouping by department would be meaningless once already
 * scoped to a single department.
 */
@Named
@RequestScoped
public class SupervisorAnalyticsBean {

    @Inject
    private AnalyticsService analyticsService;

    @Inject
    private UserRepository userRepository;

    private String departmentId;
    private String departmentName;

    private LocalDate fromDate;
    private LocalDate toDate;
    private TrendGranularity granularity = TrendGranularity.DAILY;

    private List<NameCountResponse> statusDistribution;
    private List<NameCountResponse> priorityDistribution;
    private List<NameCountResponse> categoryDistribution;
    private SlaAnalyticsResponse slaAnalytics;
    private ResolutionAnalyticsResponse resolutionAnalytics;
    private List<TechnicianWorkloadResponse> technicianWorkload;
    private List<TicketTrendPointResponse> trends;

    private String statusChartJson;
    private String priorityChartJson;
    private String categoryChartJson;
    private String trendChartJson;

    @PostConstruct
    public void init() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User supervisor = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user could not be resolved"));
        departmentId = supervisor.getDepartmentId();
        departmentName = supervisor.getDepartmentName();

        toDate = LocalDate.now();
        fromDate = toDate.minusDays(29);
        refresh();
    }

    public void refresh() {
        Instant from = startOfDay(fromDate);
        Instant to = endOfDay(toDate);

        statusDistribution = analyticsService.statusDistribution(departmentId, from, to);
        priorityDistribution = analyticsService.priorityDistribution(departmentId, from, to);
        categoryDistribution = analyticsService.categoryDistribution(departmentId, from, to);
        slaAnalytics = analyticsService.slaAnalytics(departmentId, from, to);
        resolutionAnalytics = analyticsService.resolutionAnalytics(departmentId, from, to);
        technicianWorkload = analyticsService.technicianWorkload(departmentId);
        trends = analyticsService.ticketTrends(departmentId, from, to, granularity);

        statusChartJson = ChartJsonSupport.barChartJson(statusDistribution);
        priorityChartJson = ChartJsonSupport.pieChartJson(priorityDistribution);
        categoryChartJson = ChartJsonSupport.barChartJson(categoryDistribution);
        trendChartJson = ChartJsonSupport.lineChartJson(trends);
    }

    private Instant startOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay(ZoneId.systemDefault()).toInstant();
    }

    private Instant endOfDay(LocalDate date) {
        return date == null ? null
                : date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).minusNanos(1).toInstant();
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public LocalDate getFromDate() {
        return fromDate;
    }

    public void setFromDate(LocalDate fromDate) {
        this.fromDate = fromDate;
    }

    public LocalDate getToDate() {
        return toDate;
    }

    public void setToDate(LocalDate toDate) {
        this.toDate = toDate;
    }

    public TrendGranularity getGranularity() {
        return granularity;
    }

    public void setGranularity(TrendGranularity granularity) {
        this.granularity = granularity;
    }

    public TrendGranularity[] getGranularities() {
        return TrendGranularity.values();
    }

    public List<NameCountResponse> getStatusDistribution() {
        return statusDistribution;
    }

    public List<NameCountResponse> getPriorityDistribution() {
        return priorityDistribution;
    }

    public List<NameCountResponse> getCategoryDistribution() {
        return categoryDistribution;
    }

    public SlaAnalyticsResponse getSlaAnalytics() {
        return slaAnalytics;
    }

    public ResolutionAnalyticsResponse getResolutionAnalytics() {
        return resolutionAnalytics;
    }

    public List<TechnicianWorkloadResponse> getTechnicianWorkload() {
        return technicianWorkload;
    }

    public List<TicketTrendPointResponse> getTrends() {
        return trends;
    }

    public String getStatusChartJson() {
        return statusChartJson;
    }

    public String getPriorityChartJson() {
        return priorityChartJson;
    }

    public String getCategoryChartJson() {
        return categoryChartJson;
    }

    public String getTrendChartJson() {
        return trendChartJson;
    }
}
