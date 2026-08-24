package com.example.demo.web;

import com.example.demo.dto.NameCountResponse;
import com.example.demo.dto.ResolutionAnalyticsResponse;
import com.example.demo.dto.SlaAnalyticsResponse;
import com.example.demo.dto.SupervisorTicketSummaryResponse;
import com.example.demo.dto.TechnicianWorkloadResponse;
import com.example.demo.model.Category;
import com.example.demo.model.Department;
import com.example.demo.model.enums.SlaStatus;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.service.AdminTicketService;
import com.example.demo.service.AnalyticsService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.primefaces.model.DefaultStreamedContent;
import org.primefaces.model.StreamedContent;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Admin Reports (Phase 9). Every report reuses existing, already-tested query paths rather than
 * inventing eight separate report engines: the detailed ticket-level report is
 * {@link AdminTicketService#searchForExport} - the same filtered search Admin's ticket list
 * already uses, just unpaged and exportable - and the aggregate reports (department/category/
 * priority/SLA/resolution/technician workload) are {@link AnalyticsService}'s existing
 * aggregations. Two CSV exports cover all eight named report types from the spec: the ticket-level
 * export (which, filtered by status/department/category/priority/SLA status, IS the Ticket
 * Summary/Status/Department/Category/Priority report) and one combined analytics-summary export
 * (SLA Performance + Resolution Time + Technician Workload sections).
 */
@Named
@RequestScoped
public class AdminReportsBean {

    @Inject
    private AdminTicketService adminTicketService;

    @Inject
    private AnalyticsService analyticsService;

    @Inject
    private DepartmentRepository departmentRepository;

    @Inject
    private CategoryRepository categoryRepository;

    private List<Department> departments;
    private List<Category> categories;

    private LocalDate fromDate;
    private LocalDate toDate;
    private String departmentId;
    private String categoryId;
    private TicketPriority priority;
    private TicketStatus status;
    private SlaStatus slaStatus;

    private List<SupervisorTicketSummaryResponse> ticketReport;
    private List<NameCountResponse> departmentReport;
    private List<NameCountResponse> categoryReport;
    private List<NameCountResponse> priorityReport;
    private SlaAnalyticsResponse slaReport;
    private ResolutionAnalyticsResponse resolutionReport;
    private List<TechnicianWorkloadResponse> technicianReport;

    @PostConstruct
    public void init() {
        departments = departmentRepository.findByActiveTrue();
        categories = categoryRepository.findByActiveTrue();
        toDate = LocalDate.now();
        fromDate = toDate.minusDays(29);
        runReports();
    }

    /** Re-runs every report against the current filter selection. */
    public void runReports() {
        Instant from = startOfDay(fromDate);
        Instant to = endOfDay(toDate);

        ticketReport = adminTicketService.searchForExport(null, departmentId, status, priority, categoryId,
                slaStatus, from, to);
        departmentReport = analyticsService.departmentDistribution(from, to);
        categoryReport = analyticsService.categoryDistribution(departmentId, from, to);
        priorityReport = analyticsService.priorityDistribution(departmentId, from, to);
        slaReport = analyticsService.slaAnalytics(departmentId, from, to);
        resolutionReport = analyticsService.resolutionAnalytics(departmentId, from, to);
        technicianReport = analyticsService.technicianWorkload(departmentId);
    }

    // p:fileDownload's "value" is a plain JSF value-expression (a getter), evaluated lazily only
    // when its enclosing commandButton is actually clicked (FileDownloadActionListener), not an
    // arbitrary method call - hence the getX() naming here rather than an action-style method.
    public StreamedContent getTicketReportCsv() {
        List<String> headers = List.of("Complaint ID", "Title", "Student / Faculty", "Department", "Category", "Priority",
                "Status", "SLA Status", "Technician", "Created At");
        List<List<String>> rows = new ArrayList<>();
        for (SupervisorTicketSummaryResponse ticket : ticketReport) {
            rows.add(List.of(
                    nullToEmpty(ticket.getTicketId()),
                    nullToEmpty(ticket.getTitle()),
                    nullToEmpty(ticket.getUserName()),
                    nullToEmpty(ticket.getDepartmentName()),
                    nullToEmpty(ticket.getCategoryName()),
                    nullToEmpty(ticket.getPriority()),
                    nullToEmpty(ticket.getStatus()),
                    nullToEmpty(ticket.getSlaStatus()),
                    nullToEmpty(ticket.getAssignedTechnicianName()),
                    ticket.getCreatedAt() == null ? "" : ticket.getCreatedAt().toString()));
        }
        return csvContent("complaint-report.csv", CsvSupport.buildCsv(headers, rows));
    }

    public StreamedContent getAnalyticsSummaryCsv() {
        StringBuilder csv = new StringBuilder();

        csv.append(CsvSupport.buildCsv(List.of("Department Report"), List.of()));
        csv.append(CsvSupport.buildCsv(List.of("Department", "Complaint Count"), toRows(departmentReport)));
        csv.append("\r\n");

        csv.append(CsvSupport.buildCsv(List.of("Category Report"), List.of()));
        csv.append(CsvSupport.buildCsv(List.of("Category", "Complaint Count"), toRows(categoryReport)));
        csv.append("\r\n");

        csv.append(CsvSupport.buildCsv(List.of("Priority Report"), List.of()));
        csv.append(CsvSupport.buildCsv(List.of("Priority", "Complaint Count"), toRows(priorityReport)));
        csv.append("\r\n");

        csv.append(CsvSupport.buildCsv(List.of("SLA Performance Report"), List.of()));
        csv.append(CsvSupport.buildCsv(
                List.of("Within SLA", "At Risk", "Breached", "Completed Within SLA", "Completed After Breach",
                        "Compliance %"),
                List.of(List.of(
                        String.valueOf(slaReport.getWithinSla()),
                        String.valueOf(slaReport.getAtRisk()),
                        String.valueOf(slaReport.getBreached()),
                        String.valueOf(slaReport.getCompletedWithinSla()),
                        String.valueOf(slaReport.getCompletedAfterBreach()),
                        slaReport.getCompliancePercent() == null ? "N/A"
                                : String.format("%.1f", slaReport.getCompliancePercent())))));
        csv.append("\r\n");

        csv.append(CsvSupport.buildCsv(List.of("Resolution Time Report"), List.of()));
        csv.append(CsvSupport.buildCsv(
                List.of("Sample Size", "Average Minutes", "Fastest Minutes", "Longest Minutes", "Total Resolved",
                        "Total Closed"),
                List.of(List.of(
                        String.valueOf(resolutionReport.getSampleSize()),
                        resolutionReport.getAverageResolutionMinutes() == null ? "N/A"
                                : String.format("%.1f", resolutionReport.getAverageResolutionMinutes()),
                        resolutionReport.getFastestResolutionMinutes() == null ? "N/A"
                                : resolutionReport.getFastestResolutionMinutes().toString(),
                        resolutionReport.getLongestResolutionMinutes() == null ? "N/A"
                                : resolutionReport.getLongestResolutionMinutes().toString(),
                        String.valueOf(resolutionReport.getTotalResolved()),
                        String.valueOf(resolutionReport.getTotalClosed())))));
        csv.append("\r\n");

        csv.append(CsvSupport.buildCsv(List.of("Technician Workload Report"), List.of()));
        List<List<String>> technicianRows = new ArrayList<>();
        for (TechnicianWorkloadResponse technician : technicianReport) {
            technicianRows.add(List.of(
                    nullToEmpty(technician.getTechnicianName()),
                    String.valueOf(technician.getAssigned()),
                    String.valueOf(technician.getInProgress()),
                    String.valueOf(technician.getResolved()),
                    String.valueOf(technician.getOpen())));
        }
        csv.append(CsvSupport.buildCsv(
                List.of("Technician", "Assigned", "In Progress", "Resolved", "Open"), technicianRows));

        return csvContent("analytics-summary-report.csv", csv.toString());
    }

    private List<List<String>> toRows(List<NameCountResponse> buckets) {
        List<List<String>> rows = new ArrayList<>();
        for (NameCountResponse bucket : buckets) {
            rows.add(List.of(nullToEmpty(bucket.getName()), String.valueOf(bucket.getCount())));
        }
        return rows;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private StreamedContent csvContent(String fileName, String csv) {
        byte[] bytes = csv.getBytes(StandardCharsets.UTF_8);
        return DefaultStreamedContent.builder()
                .name(fileName)
                .contentType("text/csv")
                .stream(() -> new ByteArrayInputStream(bytes))
                .build();
    }

    private Instant startOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay(ZoneId.systemDefault()).toInstant();
    }

    private Instant endOfDay(LocalDate date) {
        return date == null ? null
                : date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).minusNanos(1).toInstant();
    }

    public List<Department> getDepartments() {
        return departments;
    }

    public List<Category> getCategories() {
        return categories;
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

    public String getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(String departmentId) {
        this.departmentId = departmentId;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }

    public TicketPriority getPriority() {
        return priority;
    }

    public void setPriority(TicketPriority priority) {
        this.priority = priority;
    }

    public TicketStatus getStatus() {
        return status;
    }

    public void setStatus(TicketStatus status) {
        this.status = status;
    }

    public SlaStatus getSlaStatus() {
        return slaStatus;
    }

    public void setSlaStatus(SlaStatus slaStatus) {
        this.slaStatus = slaStatus;
    }

    public TicketPriority[] getPriorities() {
        return TicketPriority.values();
    }

    public TicketStatus[] getStatuses() {
        return TicketStatus.values();
    }

    public SlaStatus[] getSlaStatuses() {
        return SlaStatus.values();
    }

    public List<SupervisorTicketSummaryResponse> getTicketReport() {
        return ticketReport;
    }

    public List<NameCountResponse> getDepartmentReport() {
        return departmentReport;
    }

    public List<NameCountResponse> getCategoryReport() {
        return categoryReport;
    }

    public List<NameCountResponse> getPriorityReport() {
        return priorityReport;
    }

    public SlaAnalyticsResponse getSlaReport() {
        return slaReport;
    }

    public ResolutionAnalyticsResponse getResolutionReport() {
        return resolutionReport;
    }

    public List<TechnicianWorkloadResponse> getTechnicianReport() {
        return technicianReport;
    }
}
