package com.example.demo.web;

import com.example.demo.dto.AdminDashboardResponse;
import com.example.demo.service.AdminDashboardService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

@Named
@RequestScoped
public class AdminDashboardBean {

    @Inject
    private AdminDashboardService adminDashboardService;

    private AdminDashboardResponse statistics;

    @PostConstruct
    public void init() {
        statistics = adminDashboardService.getStatistics();
    }

    public AdminDashboardResponse getStatistics() {
        return statistics;
    }
}
