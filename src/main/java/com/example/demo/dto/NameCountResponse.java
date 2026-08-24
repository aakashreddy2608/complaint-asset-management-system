package com.example.demo.dto;

/**
 * Generic (label, count) bucket reused for every distribution chart (status/priority/category/
 * department) - these all have the identical shape, so one DTO covers all of them rather than
 * four near-duplicate classes.
 */
public class NameCountResponse {

    private final String name;
    private final long count;

    public NameCountResponse(String name, long count) {
        this.name = name;
        this.count = count;
    }

    public String getName() {
        return name;
    }

    public long getCount() {
        return count;
    }
}
