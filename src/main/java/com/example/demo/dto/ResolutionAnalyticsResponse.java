package com.example.demo.dto;

/**
 * Resolution-time metrics computed from actual {@code createdAt}/{@code resolvedAt} timestamps
 * (never browser/UI time). {@code averageResolutionMinutes}/{@code fastestResolutionMinutes}/
 * {@code longestResolutionMinutes} are {@code null} when {@code sampleSize} is 0, so the UI can
 * render a real empty state ("No resolved tickets in this period") instead of a fabricated 0.
 */
public class ResolutionAnalyticsResponse {

    private final long sampleSize;
    private final Double averageResolutionMinutes;
    private final Long fastestResolutionMinutes;
    private final Long longestResolutionMinutes;
    private final long totalResolved;
    private final long totalClosed;

    public ResolutionAnalyticsResponse(long sampleSize, Double averageResolutionMinutes,
                                        Long fastestResolutionMinutes, Long longestResolutionMinutes,
                                        long totalResolved, long totalClosed) {
        this.sampleSize = sampleSize;
        this.averageResolutionMinutes = averageResolutionMinutes;
        this.fastestResolutionMinutes = fastestResolutionMinutes;
        this.longestResolutionMinutes = longestResolutionMinutes;
        this.totalResolved = totalResolved;
        this.totalClosed = totalClosed;
    }

    public long getSampleSize() {
        return sampleSize;
    }

    public Double getAverageResolutionMinutes() {
        return averageResolutionMinutes;
    }

    public Long getFastestResolutionMinutes() {
        return fastestResolutionMinutes;
    }

    public Long getLongestResolutionMinutes() {
        return longestResolutionMinutes;
    }

    public long getTotalResolved() {
        return totalResolved;
    }

    public long getTotalClosed() {
        return totalClosed;
    }
}
