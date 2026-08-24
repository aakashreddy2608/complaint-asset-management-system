package com.example.demo.dto;

public class TechnicianWorkloadResponse {

    private final String technicianId;
    private final String technicianName;
    private final long assigned;
    private final long inProgress;
    private final long resolved;
    private final long open;

    public TechnicianWorkloadResponse(String technicianId, String technicianName, long assigned,
                                       long inProgress, long resolved, long open) {
        this.technicianId = technicianId;
        this.technicianName = technicianName;
        this.assigned = assigned;
        this.inProgress = inProgress;
        this.resolved = resolved;
        this.open = open;
    }

    public String getTechnicianId() {
        return technicianId;
    }

    public String getTechnicianName() {
        return technicianName;
    }

    public long getAssigned() {
        return assigned;
    }

    public long getInProgress() {
        return inProgress;
    }

    public long getResolved() {
        return resolved;
    }

    public long getOpen() {
        return open;
    }
}
