package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

public class DepartmentRequest {

    @NotBlank
    private String departmentCode;

    @NotBlank
    private String departmentName;

    private String description;

    public String getDepartmentCode() {
        return departmentCode;
    }

    public void setDepartmentCode(String departmentCode) {
        this.departmentCode = departmentCode;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public void setDepartmentName(String departmentName) {
        this.departmentName = departmentName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
