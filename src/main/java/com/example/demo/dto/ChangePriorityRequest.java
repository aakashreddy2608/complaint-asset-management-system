package com.example.demo.dto;

import com.example.demo.model.enums.TicketPriority;
import jakarta.validation.constraints.NotNull;

public class ChangePriorityRequest {

    @NotNull
    private TicketPriority priority;

    public TicketPriority getPriority() {
        return priority;
    }

    public void setPriority(TicketPriority priority) {
        this.priority = priority;
    }
}
