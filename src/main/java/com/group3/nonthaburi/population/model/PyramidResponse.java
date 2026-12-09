package com.group3.nonthaburi.population.model;

import java.util.List;

public record PyramidResponse(int year, List<String> groups, List<Long> male, List<Long> female) {
    public PyramidResponse {
        groups = List.copyOf(groups);
        male = List.copyOf(male);
        female = List.copyOf(female);
        if (groups.size() != male.size() || groups.size() != female.size()) {
            throw new IllegalArgumentException("Age groups and population series must have matching lengths.");
        }
    }
}
