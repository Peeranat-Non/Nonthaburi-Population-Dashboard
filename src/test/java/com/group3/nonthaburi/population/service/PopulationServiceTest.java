package com.group3.nonthaburi.population.service;

import com.group3.nonthaburi.population.model.DashboardView;
import com.group3.nonthaburi.population.model.PopulationFilter;
import com.group3.nonthaburi.population.model.PopulationRecord;
import com.group3.nonthaburi.population.repository.InMemoryPopulationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class PopulationServiceTest {
    private InMemoryPopulationRepository repository;
    private PopulationService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryPopulationRepository();
        service = new PopulationService(repository, mock(PopulationDataProvider.class));
        repository.replaceAll(List.of(
                new PopulationRecord(0, "2567", "นนทบุรี", "-", "ในเขต", "อำเภอเมือง", "อายุ 20 ปี", "ชาย", 100),
                new PopulationRecord(0, "2567", "นนทบุรี", "-", "ในเขต", "อำเภอเมือง", "อายุ 20 ปี", "หญิง", 120),
                new PopulationRecord(0, "2566", "นนทบุรี", "-", "นอกเขต", "อำเภอบางกรวย", "อายุ 30 ปี", "ชาย", 50)));
    }

    @Test
    void dashboardAppliesFiltersAndAggregatesVisiblePopulation() {
        PopulationFilter filter = new PopulationFilter(
                "เมือง", "2567", PopulationFilter.ALL, PopulationFilter.ALL, PopulationFilter.ALL, 100);

        DashboardView dashboard = service.dashboard(filter);

        assertEquals(2, dashboard.filteredCount());
        assertEquals(100, dashboard.maleCount());
        assertEquals(120, dashboard.femaleCount());
        assertEquals(1, dashboard.districtCount());
        assertEquals("อำเภอเมือง", dashboard.districtSummaries().get(0).district());
    }

    @Test
    void csvExportsAllMatchingRowsAndEscapesCommas() {
        service.add("2567", "นนทบุรี,ทดสอบ", "ในเขต", "อำเภอเมือง", "อายุ 20 ปี", "ชาย", 7);
        PopulationFilter filter = new PopulationFilter(
                "", "2567", PopulationFilter.ALL, PopulationFilter.ALL, PopulationFilter.ALL, 100);

        String csv = service.exportCsv(filter);

        assertEquals(4, csv.split("\\r\\n").length);
        org.junit.jupiter.api.Assertions.assertTrue(csv.contains("\"นนทบุรี,ทดสอบ\""));
    }
}
