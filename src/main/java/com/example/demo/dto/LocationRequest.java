package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

public class LocationRequest {

    @NotBlank
    private String code;

    @NotBlank
    private String name;

    private String address;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }
}
