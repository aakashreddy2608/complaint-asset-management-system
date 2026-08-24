package com.example.demo.dto;

/** One point on the ticket-volume trend chart - a date-bucket label (day/week/month) and its count. */
public class TicketTrendPointResponse {

    private final String label;
    private final long count;

    public TicketTrendPointResponse(String label, long count) {
        this.label = label;
        this.count = count;
    }

    public String getLabel() {
        return label;
    }

    public long getCount() {
        return count;
    }
}
