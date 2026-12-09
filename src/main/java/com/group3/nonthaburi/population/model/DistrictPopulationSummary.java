package com.group3.nonthaburi.population.model;

public record DistrictPopulationSummary(
        String district,
        long maleCount,
        long femaleCount,
        long total,
        double malePercent,
        double femalePercent) {
}
