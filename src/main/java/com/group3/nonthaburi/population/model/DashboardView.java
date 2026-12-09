package com.group3.nonthaburi.population.model;

import java.util.List;

public record DashboardView(
        List<PopulationRecord> displayedRecords,
        int filteredCount,
        int rowCount,
        long maleCount,
        long femaleCount,
        long totalPopulation,
        long districtCount,
        double malePercent,
        String metricYear,
        List<DistrictPopulationSummary> districtSummaries,
        PaginationView pagination) {
}
