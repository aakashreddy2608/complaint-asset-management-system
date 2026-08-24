package com.example.demo.exception;

public class TicketValidationException extends RuntimeException {

    public TicketValidationException(String message) {
        super(message);
    }
}
