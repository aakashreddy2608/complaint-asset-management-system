package com.example.demo.dto;

public class AdminDashboardResponse {

    private final long totalUsers;
    private final long activeUsers;
    private final long totalSupervisors;
    private final long totalTechnicians;
    private final long totalDepartments;
    private final long totalAssets;
    private final long activeAssets;
    private final long totalTickets;
    private final long openTickets;
    private final long inProgressTickets;
    private final long waitingForUserTickets;
    private final long resolvedTickets;
    private final long closedTickets;
    private final long reopenedTickets;
    private final long slaAtRisk;
    private final long slaBreached;

    public AdminDashboardResponse(long totalUsers, long activeUsers, long totalSupervisors, long totalTechnicians,
                                   long totalDepartments, long totalAssets, long activeAssets, long totalTickets,
                                   long openTickets, long inProgressTickets, long waitingForUserTickets,
                                   long resolvedTickets, long closedTickets, long reopenedTickets, long slaAtRisk,
                                   long slaBreached) {
        this.totalUsers = totalUsers;
        this.activeUsers = activeUsers;
        this.totalSupervisors = totalSupervisors;
        this.totalTechnicians = totalTechnicians;
        this.totalDepartments = totalDepartments;
        this.totalAssets = totalAssets;
        this.activeAssets = activeAssets;
        this.totalTickets = totalTickets;
        this.openTickets = openTickets;
        this.inProgressTickets = inProgressTickets;
        this.waitingForUserTickets = waitingForUserTickets;
        this.resolvedTickets = resolvedTickets;
        this.closedTickets = closedTickets;
        this.reopenedTickets = reopenedTickets;
        this.slaAtRisk = slaAtRisk;
        this.slaBreached = slaBreached;
    }

    public long getTotalUsers() {
        return totalUsers;
    }

    public long getActiveUsers() {
        return activeUsers;
    }

    public long getTotalSupervisors() {
        return totalSupervisors;
    }

    public long getTotalTechnicians() {
        return totalTechnicians;
    }

    public long getTotalDepartments() {
        return totalDepartments;
    }

    public long getTotalAssets() {
        return totalAssets;
    }

    public long getActiveAssets() {
        return activeAssets;
    }

    public long getTotalTickets() {
        return totalTickets;
    }

    public long getOpenTickets() {
        return openTickets;
    }

    public long getInProgressTickets() {
        return inProgressTickets;
    }

    public long getWaitingForUserTickets() {
        return waitingForUserTickets;
    }

    public long getResolvedTickets() {
        return resolvedTickets;
    }

    public long getClosedTickets() {
        return closedTickets;
    }

    public long getReopenedTickets() {
        return reopenedTickets;
    }

    public long getSlaAtRisk() {
        return slaAtRisk;
    }

    public long getSlaBreached() {
        return slaBreached;
    }
}
