package com.group3.nonthaburi.population.model;

import java.util.List;

public record TrendResponse(List<Integer> years, List<Long> population, List<Double> elderlyPercent) {
    public TrendResponse {
        years = List.copyOf(years);
        population = List.copyOf(population);
        elderlyPercent = List.copyOf(elderlyPercent);
        if (years.size() != population.size() || years.size() != elderlyPercent.size()) {
            throw new IllegalArgumentException("Trend series must have matching lengths.");
        }
    }
}
