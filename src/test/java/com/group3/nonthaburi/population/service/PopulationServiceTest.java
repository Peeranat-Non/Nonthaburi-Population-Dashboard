package com.group3.nonthaburi.population.service;

import com.group3.nonthaburi.population.controller.PopulationController;
import com.group3.nonthaburi.population.model.DashboardView;
import com.group3.nonthaburi.population.model.PopulationFilter;
import com.group3.nonthaburi.population.model.PopulationRecord;
import com.group3.nonthaburi.population.model.PyramidResponse;
import com.group3.nonthaburi.population.model.TrendResponse;
import com.group3.nonthaburi.population.repository.InMemoryPopulationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PopulationServiceTest {
    private InMemoryPopulationRepository repository;
    private PopulationService service;
    private PopulationDataProvider dataProvider;

    @BeforeEach
    void setUp() {
        repository = new InMemoryPopulationRepository();
        dataProvider = mock(PopulationDataProvider.class);
        service = new PopulationService(repository, dataProvider);
        repository.replaceAll(List.of(
                new PopulationRecord(0, "2567", "นนทบุรี", "-", "ในเขต", "อำเภอเมือง", "อายุ 20 ปี", "ชาย", 100),
                new PopulationRecord(0, "2567", "นนทบุรี", "-", "ในเขต", "อำเภอเมือง", "อายุ 20 ปี", "หญิง", 120),
                new PopulationRecord(0, "2567", "นนทบุรี", "-", "นอกเขต", "อำเภอบางกรวย", "อายุ 30 ปี", "ชาย", 1_317_699),
                new PopulationRecord(0, "2566", "นนทบุรี", "-", "นอกเขต", "อำเภอบางกรวย", "เกิดปีจันทรคติ", "ชาย", 2),
                new PopulationRecord(0, "2566", "นนทบุรี", "-", "นอกเขต", "อำเภอบางกรวย", "อายุ 1 ปี", "หญิง", 1_308_090),
                new PopulationRecord(0, "2568", "นนทบุรี", "-", "ในเขต", "อำเภอเมือง", "อายุ 85 ปี", "ชาย", 1_000_000),
                new PopulationRecord(0, "2568", "นนทบุรี", "-", "ในเขต", "อำเภอเมือง", "อายุมากกว่า 100 ปี", "หญิง", 322_280)));
    }

    @Test
    void selectedTableYearDoesNotChangeLatestYearSummary() {
        PopulationFilter filter = new PopulationFilter(
                "เมือง", "2567", PopulationFilter.ALL, PopulationFilter.ALL, PopulationFilter.ALL, 100);

        DashboardView dashboard = service.dashboard(filter);

        assertEquals(2, dashboard.filteredCount());
        assertEquals(2, dashboard.rowCount());
        assertEquals(1_000_000, dashboard.maleCount());
        assertEquals(322_280, dashboard.femaleCount());
        assertEquals(1_322_280, dashboard.totalPopulation());
        assertEquals(1, dashboard.districtCount());
        assertEquals("2568", dashboard.metricYear());
        assertEquals("อำเภอเมือง", dashboard.districtSummaries().get(0).district());
    }

    @Test
    void missingYearDefaultsTableToAllYearsAndSummaryToLatestYear() {
        ExtendedModelMap model = new ExtendedModelMap();
        PopulationController controller = new PopulationController(service);

        controller.dashboard("", null, PopulationFilter.ALL, PopulationFilter.ALL,
                PopulationFilter.ALL, "abc", "abc", model);

        PopulationFilter selectedFilter = (PopulationFilter) model.get("filter");
        DashboardView dashboard = (DashboardView) model.get("dashboard");
        assertEquals(PopulationFilter.ALL, selectedFilter.year());
        assertEquals(20, selectedFilter.limit());
        assertEquals(1, model.get("page"));
        assertEquals(7, dashboard.filteredCount());
        assertEquals(7, dashboard.displayedRecords().size());
        assertEquals(2, dashboard.rowCount());
        assertEquals(1_322_280, dashboard.totalPopulation());
        assertEquals("2568", dashboard.metricYear());
        assertEquals(List.of("2568", "2567", "2566"), service.years());
    }

    @Test
    void allYearsKeepsEveryTableRowButSummarizesLatestYear() {
        PopulationFilter filter = new PopulationFilter(
                "", PopulationFilter.ALL, PopulationFilter.ALL, PopulationFilter.ALL, PopulationFilter.ALL, -1);

        DashboardView dashboard = service.dashboard(filter);

        assertEquals(7, dashboard.filteredCount());
        assertEquals(2, dashboard.rowCount());
        assertEquals("2568", dashboard.metricYear());
        assertEquals(1_322_280, dashboard.totalPopulation());
        assertEquals(3_948_291,
                dashboard.displayedRecords().stream().mapToLong(PopulationRecord::count).sum());
    }

    @Test
    void ageGroupingPreservesEachYearTotalAndSeparatelyCountsUnparseableRows() {
        for (String year : service.years()) {
            long originalPopulation = repository.findAll().stream()
                    .filter(record -> record.year().equals(year))
                    .mapToLong(PopulationRecord::count)
                    .sum();

            PopulationService.AgeGroupingResult result = service.groupByAge(year);

            assertEquals(originalPopulation, result.totalPopulation(), year);
        }

        PopulationService.AgeGroupingResult lunarYear = service.groupByAge("2566");
        assertEquals(1, lunarYear.unparseableRows());
        assertEquals(2, lunarYear.unparseablePopulation());
        assertEquals(2, lunarYear.populationByAgeGroup().get("ไม่สามารถระบุอายุ"));
    }

    @Test
    void populationPyramidDefaultsToLatestYearAndMatchesDashboardTotal() {
        PyramidResponse pyramid = service.populationPyramid(null, null);
        DashboardView dashboard = service.dashboard(new PopulationFilter(
                "", "2568", PopulationFilter.ALL, PopulationFilter.ALL, PopulationFilter.ALL, 500));

        assertEquals(2568, pyramid.year());
        assertEquals(dashboard.totalPopulation(), pyramid.male().stream().mapToLong(Long::longValue).sum()
                + pyramid.female().stream().mapToLong(Long::longValue).sum());
        assertEquals("0-4", pyramid.groups().get(0));
        assertEquals("80-84", pyramid.groups().get(16));
        assertEquals("85+", pyramid.groups().get(17));
        assertEquals("ไม่สามารถระบุอายุ", pyramid.groups().get(18));
    }

    @Test
    void populationPyramidPreservesUnparseableAgeAndCanFilterByDistrict() {
        PyramidResponse lunarYear = service.populationPyramid(2566, null);
        PyramidResponse district = service.populationPyramid(2567, "อำเภอเมือง");
        DashboardView districtDashboard = service.dashboard(new PopulationFilter(
                "", "2567", "อำเภอเมือง", PopulationFilter.ALL, PopulationFilter.ALL, 500));

        assertEquals(2, lunarYear.male().get(lunarYear.groups().indexOf("ไม่สามารถระบุอายุ")));
        assertEquals(1_308_092, lunarYear.male().stream().mapToLong(Long::longValue).sum()
                + lunarYear.female().stream().mapToLong(Long::longValue).sum());
        assertEquals(220, district.male().stream().mapToLong(Long::longValue).sum()
                + district.female().stream().mapToLong(Long::longValue).sum());
        assertEquals(1_322_280, districtDashboard.totalPopulation());
    }

    @Test
    void populationTrendReturnsRealYearsInOrderWithPopulationAndElderlyShare() {
        TrendResponse trend = service.populationTrend(null);

        assertEquals(List.of(2566, 2567, 2568), trend.years());
        assertEquals(List.of(1_308_092L, 1_317_919L, 1_322_280L), trend.population());
        assertEquals(List.of(0.0, 0.0, 100.0), trend.elderlyPercent());
    }

    @Test
    void populationTrendFiltersByDistrictAndOmitsYearsWithoutDistrictData() {
        TrendResponse trend = service.populationTrend("อำเภอเมือง");

        assertEquals(List.of(2567, 2568), trend.years());
        assertEquals(List.of(220L, 1_322_280L), trend.population());
        assertEquals(List.of(0.0, 100.0), trend.elderlyPercent());
    }

    @Test
    void populationTrendReturnsOnePointWhenOnlyOneYearHasData() {
        repository.replaceAll(List.of(record("ในเขต", "พื้นที่ A", "อายุ 65 ปี")));

        TrendResponse trend = service.populationTrend(PopulationFilter.ALL);

        assertEquals(List.of(2568), trend.years());
        assertEquals(List.of(1L), trend.population());
        assertEquals(List.of(100.0), trend.elderlyPercent());
    }

    @Test
    void reloadNormalizesZoneAliasesAndAreaOptionsAreUnique() {
        when(dataProvider.load()).thenReturn(new PopulationDataProvider.LoadResult(List.of(
                record("ในเขตปกครอง", "พื้นที่ A", "อายุ 1 ปี"),
                record("ในเขตการปกครอง", "พื้นที่ A", "อายุ 2 ปี"),
                record("นอกเขตปกครอง", "พื้นที่ B", "อายุ 1 ปี"),
                record("นอกเขตการปกครอง", "พื้นที่ B", "อายุ 2 ปี")), false));

        service.reload();

        assertEquals(List.of("ในเขตปกครอง", "ในเขตปกครอง", "นอกเขตปกครอง", "นอกเขตปกครอง"),
                repository.findAll().stream().map(PopulationRecord::zone).toList());
        assertEquals(List.of("พื้นที่ A", "พื้นที่ B"), service.areas(PopulationFilter.ALL));
    }

    @Test
    void csvExportsAllMatchingRowsAndEscapesCommas() {
        service.add("2567", "นนทบุรี,ทดสอบ", "ในเขต", "อำเภอเมือง", "อายุ 20 ปี", "ชาย", 7);
        PopulationFilter filter = new PopulationFilter(
                "", "2567", PopulationFilter.ALL, PopulationFilter.ALL, PopulationFilter.ALL, 100);

        String csv = service.exportCsv(filter);

        assertEquals(5, csv.split("\\r\\n").length);
        org.junit.jupiter.api.Assertions.assertTrue(csv.contains("\"นนทบุรี,ทดสอบ\""));
    }

    private PopulationRecord record(String zone, String area, String age) {
        return new PopulationRecord(0, "2568", "นนทบุรี", zone, area, "อำเภอเมือง", age, "ชาย", 1);
    }
}
