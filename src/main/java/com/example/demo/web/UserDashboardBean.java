package com.example.demo.web;

import com.example.demo.dto.SlaAnalyticsResponse;
import com.example.demo.dto.TicketStatisticsResponse;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.AnalyticsService;
import com.example.demo.service.TicketService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;

// Only the authenticated user's OWN statistics/SLA summary - never another user's, never
// department- or system-wide analytics. userId is resolved here from the security context, never
// accepted as a parameter, so there is nothing for a client to manipulate.
@Named
@RequestScoped
public class UserDashboardBean {

    @Inject
    private TicketService ticketService;

    @Inject
    private AnalyticsService analyticsService;

    @Inject
    private UserRepository userRepository;

    private TicketStatisticsResponse statistics;
    private SlaAnalyticsResponse slaSummary;

    @PostConstruct
    public void init() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        statistics = ticketService.getUserStatistics(username);
        userRepository.findByUsername(username)
                .ifPresent(user -> slaSummary = analyticsService.userSlaAnalytics(user.getId()));
    }

    public TicketStatisticsResponse getStatistics() {
        return statistics;
    }

    public SlaAnalyticsResponse getSlaSummary() {
        return slaSummary;
    }
}
