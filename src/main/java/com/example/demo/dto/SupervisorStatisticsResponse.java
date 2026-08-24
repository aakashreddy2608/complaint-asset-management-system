package com.example.demo.dto;

public class SupervisorStatisticsResponse {

    private final long total;
    private final long newCount;
    private final long assigned;
    private final long inProgress;
    private final long waitingForUser;
    private final long resolved;
    private final long closed;
    private final long reopened;
    private final long slaAtRisk;
    private final long slaBreached;

    public SupervisorStatisticsResponse(long total, long newCount, long assigned, long inProgress,
                                         long waitingForUser, long resolved, long closed, long reopened,
                                         long slaAtRisk, long slaBreached) {
        this.total = total;
        this.newCount = newCount;
        this.assigned = assigned;
        this.inProgress = inProgress;
        this.waitingForUser = waitingForUser;
        this.resolved = resolved;
        this.closed = closed;
        this.reopened = reopened;
        this.slaAtRisk = slaAtRisk;
        this.slaBreached = slaBreached;
    }

    public long getTotal() {
        return total;
    }

    public long getNewCount() {
        return newCount;
    }

    public long getAssigned() {
        return assigned;
    }

    public long getInProgress() {
        return inProgress;
    }

    public long getWaitingForUser() {
        return waitingForUser;
    }

    public long getResolved() {
        return resolved;
    }

    public long getClosed() {
        return closed;
    }

    public long getReopened() {
        return reopened;
    }

    public long getSlaAtRisk() {
        return slaAtRisk;
    }

    public long getSlaBreached() {
        return slaBreached;
    }
}
