package com.example.demo.web;

import com.example.demo.dto.NameCountResponse;
import com.example.demo.dto.ResolutionAnalyticsResponse;
import com.example.demo.dto.SlaAnalyticsResponse;
import com.example.demo.dto.TechnicianWorkloadResponse;
import com.example.demo.dto.TicketTrendPointResponse;
import com.example.demo.model.enums.TrendGranularity;
import com.example.demo.service.AnalyticsService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Admin's system-wide analytics (Phase 9): distribution charts, SLA/resolution metrics,
 * technician workload, and ticket trends, all scoped by an admin-editable date range. Every
 * number comes from {@link AnalyticsService}'s MongoDB aggregations - nothing here computes or
 * fabricates a value on its own. departmentId is always passed as null to AnalyticsService,
 * meaning "system-wide" - this bean has no department-scoping concept at all (that's
 * SupervisorAnalyticsBean's job).
 */
@Named
@RequestScoped
public class AdminAnalyticsBean {

    @Inject
    private AnalyticsService analyticsService;

    private LocalDate fromDate;
    private LocalDate toDate;
    private TrendGranularity granularity = TrendGranularity.DAILY;

    private List<NameCountResponse> statusDistribution;
    private List<NameCountResponse> priorityDistribution;
    private List<NameCountResponse> categoryDistribution;
    private List<NameCountResponse> departmentDistribution;
    private SlaAnalyticsResponse slaAnalytics;
    private ResolutionAnalyticsResponse resolutionAnalytics;
    private List<TechnicianWorkloadResponse> technicianWorkload;
    private List<TicketTrendPointResponse> trends;

    private String statusChartJson;
    private String priorityChartJson;
    private String categoryChartJson;
    private String departmentChartJson;
    private String trendChartJson;

    @PostConstruct
    public void init() {
        toDate = LocalDate.now();
        fromDate = toDate.minusDays(29);
        refresh();
    }

    /** Re-runs every aggregation for the currently-selected date range/granularity. */
    public void refresh() {
        Instant from = startOfDay(fromDate);
        Instant to = endOfDay(toDate);

        statusDistribution = analyticsService.statusDistribution(null, from, to);
        priorityDistribution = analyticsService.priorityDistribution(null, from, to);
        categoryDistribution = analyticsService.categoryDistribution(null, from, to);
        departmentDistribution = analyticsService.departmentDistribution(from, to);
        slaAnalytics = analyticsService.slaAnalytics(null, from, to);
        resolutionAnalytics = analyticsService.resolutionAnalytics(null, from, to);
        technicianWorkload = analyticsService.technicianWorkload(null);
        trends = analyticsService.ticketTrends(null, from, to, granularity);

        statusChartJson = ChartJsonSupport.barChartJson(statusDistribution);
        priorityChartJson = ChartJsonSupport.pieChartJson(priorityDistribution);
        categoryChartJson = ChartJsonSupport.barChartJson(categoryDistribution);
        departmentChartJson = ChartJsonSupport.barChartJson(departmentDistribution);
        trendChartJson = ChartJsonSupport.lineChartJson(trends);
    }

    private Instant startOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay(ZoneId.systemDefault()).toInstant();
    }

    private Instant endOfDay(LocalDate date) {
        return date == null ? null
                : date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).minusNanos(1).toInstant();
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

    public List<NameCountResponse> getDepartmentDistribution() {
        return departmentDistribution;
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

    public String getDepartmentChartJson() {
        return departmentChartJson;
    }

    public String getTrendChartJson() {
        return trendChartJson;
    }
}
