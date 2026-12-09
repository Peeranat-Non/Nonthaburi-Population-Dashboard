package com.group3.nonthaburi.population.service;

import com.group3.nonthaburi.population.model.DashboardView;
import com.group3.nonthaburi.population.model.PaginationView;
import com.group3.nonthaburi.population.model.PopulationFilter;
import com.group3.nonthaburi.population.model.PopulationRecord;
import com.group3.nonthaburi.population.repository.InMemoryPopulationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class PopulationPaginationTest {
    private static final int TOTAL_ROWS = 13_142;

    private InMemoryPopulationRepository repository;
    private PopulationService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryPopulationRepository();
        service = new PopulationService(repository, mock(PopulationDataProvider.class));
        repository.replaceAll(IntStream.range(0, TOTAL_ROWS)
                .mapToObj(index -> new PopulationRecord(
                        0,
                        "2568",
                        "นนทบุรี",
                        "-",
                        "พื้นที่ทดสอบ",
                        "อำเภอทดสอบ",
                        "อายุ " + (index % 100 + 1) + " ปี",
                        index % 2 == 0 ? "ชาย" : "หญิง",
                        1))
                .toList());
    }

    @Test
    void calculatesPageCountsForAllowedLimitsAndTwoRowsOnLastTwentyRowPage() {
        assertEquals(658, service.dashboard(filter(20), "1").pagination().totalPages());
        assertEquals(263, service.dashboard(filter(50), "1").pagination().totalPages());
        assertEquals(132, service.dashboard(filter(100), "1").pagination().totalPages());

        DashboardView lastPage = service.dashboard(filter(20), "658");
        assertEquals(2, lastPage.displayedRecords().size());
        assertEquals(13_142, lastPage.pagination().totalRows());
        assertEquals(20, lastPage.pagination().limit());
        assertEquals(13_141, lastPage.pagination().startRow());
        assertEquals(13_142, lastPage.pagination().endRow());
    }

    @Test
    void normalizesInvalidPageAndLimitInputs() {
        for (String invalidPage : List.of("0", "-1", "abc")) {
            assertEquals(1, service.dashboard(filter(20), invalidPage).pagination().page());
        }
        assertEquals(658, service.dashboard(filter(20), "9999").pagination().page());
        assertEquals(20, service.dashboard(filter(500), "1").pagination().limit());
        assertEquals(20, service.dashboard(filter(20), null).pagination().limit());
    }

    @Test
    void createsFirstMiddleLastAndShortPageNumberLists() {
        assertEquals(java.util.Arrays.asList(1, 2, 3, null, 658), pageNumbers("1"));
        assertEquals(java.util.Arrays.asList(1, null, 4, 5, 6, 7, 8, null, 658), pageNumbers("6"));
        assertEquals(java.util.Arrays.asList(1, null, 656, 657, 658), pageNumbers("658"));
        assertEquals(List.of("1", "2", "3", "…", "658"), pageLabels("1"));

        repository.replaceAll(repository.findAll().subList(0, 100));
        assertEquals(List.of(1, 2, 3, 4, 5), pageNumbers("1"));
    }

    @Test
    void deletingTheOnlyRowOnLastPageClampsBackToPreviousPage() {
        repository.replaceAll(repository.findAll().subList(0, 21));

        assertTrue(repository.deleteById(21));

        assertEquals(1, service.resolvePage(filter(20), "2"));
    }

    @Test
    void emptyResultHasNoDisplayedRange() {
        repository.deleteAll();

        DashboardView dashboard = service.dashboard(filter(20), "9999");

        assertEquals(1, dashboard.pagination().page());
        assertEquals(0, dashboard.pagination().totalRows());
        assertEquals(0, dashboard.pagination().startRow());
        assertEquals(0, dashboard.pagination().endRow());
        assertTrue(dashboard.displayedRecords().isEmpty());
    }

    @Test
    void allPagesContainEveryRowExactlyOnceAndKpisDoNotDependOnCurrentPage() {
        Set<Long> recordIds = new HashSet<>();
        DashboardView firstPage = service.dashboard(filter(20), "1");
        for (int page = 1; page <= firstPage.pagination().totalPages(); page++) {
            DashboardView currentPage = service.dashboard(filter(20), Integer.toString(page));
            currentPage.displayedRecords().forEach(record -> assertTrue(recordIds.add(record.id())));
            assertEquals(firstPage.totalPopulation(), currentPage.totalPopulation());
        }

        assertEquals(TOTAL_ROWS, recordIds.size());
        assertEquals(LongStream.rangeClosed(1, TOTAL_ROWS).boxed().collect(Collectors.toSet()), recordIds);
    }

    private List<Integer> pageNumbers(String page) {
        return service.dashboard(filter(20), page).pagination().pageItems().stream()
                .map(PaginationView.PageItem::number)
                .toList();
    }

    private List<String> pageLabels(String page) {
        return service.dashboard(filter(20), page).pagination().pageItems().stream()
                .map(PaginationView.PageItem::label)
                .toList();
    }

    private PopulationFilter filter(int limit) {
        return new PopulationFilter(
                "", "2568", PopulationFilter.ALL, PopulationFilter.ALL, PopulationFilter.ALL, limit);
    }
}
