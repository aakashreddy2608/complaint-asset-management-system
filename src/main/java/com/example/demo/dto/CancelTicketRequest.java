package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

public class CancelTicketRequest {

    @NotBlank
    private String reason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
