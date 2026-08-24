package com.example.demo.web;

import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.SupervisorTicketSummaryResponse;
import com.example.demo.model.Department;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.service.AdminTicketService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.util.StringUtils;

import java.util.List;

@Named
@RequestScoped
public class AdminTicketsBean {

    private static final int PAGE_SIZE = 10;

    @Inject
    private AdminTicketService adminTicketService;

    @Inject
    private DepartmentRepository departmentRepository;

    private int page;
    private String status = "";
    private String departmentId = "";
    private String search;
    private PagedResponse<SupervisorTicketSummaryResponse> result;
    private List<Department> departments;

    public void load() {
        departments = departmentRepository.findByActiveTrue();
        TicketStatus statusFilter = StringUtils.hasText(status) ? TicketStatus.valueOf(status) : null;
        Pageable pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "createdAt"));
        result = adminTicketService.search(search, StringUtils.hasText(departmentId) ? departmentId : null,
                statusFilter, (TicketPriority) null, null, pageable);
    }

    public List<SupervisorTicketSummaryResponse> getTickets() {
        return result == null ? List.of() : result.getContent();
    }

    public List<Department> getDepartments() {
        return departments;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(String departmentId) {
        this.departmentId = departmentId;
    }

    public String getSearch() {
        return search;
    }

    public void setSearch(String search) {
        this.search = search;
    }

    public long getTotalElements() {
        return result == null ? 0 : result.getTotalElements();
    }

    public int getTotalPages() {
        return result == null ? 0 : result.getTotalPages();
    }

    public boolean isHasNext() {
        return result != null && page < result.getTotalPages() - 1;
    }

    public boolean isHasPrevious() {
        return page > 0;
    }

    public TicketStatus[] getStatuses() {
        return TicketStatus.values();
    }
}
