package com.group3.nonthaburi.population.model;

import java.util.List;

public record PaginationView(
        int page,
        int totalPages,
        int totalRows,
        int limit,
        int startRow,
        int endRow,
        List<PageItem> pageItems) {

    public PaginationView {
        pageItems = List.copyOf(pageItems);
    }

    public record PageItem(Integer number, String label) {
        public PageItem(int number) {
            this(number, Integer.toString(number));
        }

        public static PageItem ellipsis() {
            return new PageItem(null, "…");
        }
    }
}
