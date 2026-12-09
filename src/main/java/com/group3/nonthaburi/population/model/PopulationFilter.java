package com.group3.nonthaburi.population.model;

public record PopulationFilter(String query, String year, String district, String area, String sex, int limit) {
    public static final String ALL = "ทั้งหมด";

    public PopulationFilter {
        query = query == null ? "" : query.trim();
        year = normalize(year);
        district = normalize(district);
        area = normalize(area);
        sex = normalize(sex);
        if (limit != -1 && limit != 100 && limit != 500 && limit != 1000 && limit != 5000) {
            limit = 500;
        }
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? ALL : value.trim();
    }
}
