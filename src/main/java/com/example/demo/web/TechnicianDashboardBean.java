package com.example.demo.web;

import com.example.demo.dto.SupervisorStatisticsResponse;
import com.example.demo.service.TechnicianTicketService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;

@Named
@RequestScoped
public class TechnicianDashboardBean {

    @Inject
    private TechnicianTicketService technicianTicketService;

    private SupervisorStatisticsResponse statistics;

    @PostConstruct
    public void init() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        statistics = technicianTicketService.getMyStatistics(username);
    }

    public SupervisorStatisticsResponse getStatistics() {
        return statistics;
    }
}
