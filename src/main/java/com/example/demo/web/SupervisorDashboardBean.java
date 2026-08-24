package com.example.demo.web;

import com.example.demo.dto.SupervisorStatisticsResponse;
import com.example.demo.service.SupervisorTicketService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;

@Named
@RequestScoped
public class SupervisorDashboardBean {

    @Inject
    private SupervisorTicketService supervisorTicketService;

    private SupervisorStatisticsResponse statistics;

    @PostConstruct
    public void init() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        statistics = supervisorTicketService.getDepartmentStatistics(username);
    }

    public SupervisorStatisticsResponse getStatistics() {
        return statistics;
    }
}
