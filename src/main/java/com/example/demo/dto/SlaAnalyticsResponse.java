package com.example.demo.dto;

/**
 * SLA performance snapshot over whatever scope/date-range the caller requested.
 *
 * compliancePercent = completedWithinSla / (completedWithinSla + completedAfterBreach) x 100 -
 * deliberately computed only over tickets that have actually COMPLETED their SLA window
 * (resolved or closed), never over still-open WITHIN_SLA/AT_RISK/BREACHED tickets, since an
 * in-flight ticket has not yet succeeded or failed its SLA commitment. {@code compliancePercent}
 * is {@code null} (not 0) when there are zero completed-SLA tickets in scope, so the UI can show
 * a real empty state instead of a misleading "0%".
 */
public class SlaAnalyticsResponse {

    private final long withinSla;
    private final long atRisk;
    private final long breached;
    private final long completedWithinSla;
    private final long completedAfterBreach;
    private final Double compliancePercent;

    public SlaAnalyticsResponse(long withinSla, long atRisk, long breached, long completedWithinSla,
                                 long completedAfterBreach, Double compliancePercent) {
        this.withinSla = withinSla;
        this.atRisk = atRisk;
        this.breached = breached;
        this.completedWithinSla = completedWithinSla;
        this.completedAfterBreach = completedAfterBreach;
        this.compliancePercent = compliancePercent;
    }

    public long getWithinSla() {
        return withinSla;
    }

    public long getAtRisk() {
        return atRisk;
    }

    public long getBreached() {
        return breached;
    }

    public long getCompletedWithinSla() {
        return completedWithinSla;
    }

    public long getCompletedAfterBreach() {
        return completedAfterBreach;
    }

    public long getTotalCompletedSla() {
        return completedWithinSla + completedAfterBreach;
    }

    public long getTotalSlaTickets() {
        return withinSla + atRisk + breached + completedWithinSla + completedAfterBreach;
    }

    public Double getCompliancePercent() {
        return compliancePercent;
    }
}
