package com.example.demo.dto;

public class TicketStatisticsResponse {

    private final long total;
    private final long open;
    private final long inProgress;
    private final long waitingForUser;
    private final long resolved;
    private final long closed;
    private final long reopened;

    public TicketStatisticsResponse(long total, long open, long inProgress, long waitingForUser,
                                     long resolved, long closed, long reopened) {
        this.total = total;
        this.open = open;
        this.inProgress = inProgress;
        this.waitingForUser = waitingForUser;
        this.resolved = resolved;
        this.closed = closed;
        this.reopened = reopened;
    }

    public long getTotal() {
        return total;
    }

    public long getOpen() {
        return open;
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
}
