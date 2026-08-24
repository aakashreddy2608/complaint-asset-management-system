package com.example.demo.dto;

public class TechnicianOptionResponse {

    private final String id;
    private final String name;

    public TechnicianOptionResponse(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
