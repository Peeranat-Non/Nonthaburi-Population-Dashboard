package com.group3.nonthaburi.population.model;

import java.util.List;

public record DashboardView(
        List<PopulationRecord> displayedRecords,
        int filteredCount,
        long maleCount,
        long femaleCount,
        long districtCount,
        double malePercent,
        List<DistrictPopulationSummary> districtSummaries) {
}
