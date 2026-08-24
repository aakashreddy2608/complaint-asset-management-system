package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

public class ChangeCategoryRequest {

    @NotBlank
    private String categoryId;

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }
}
