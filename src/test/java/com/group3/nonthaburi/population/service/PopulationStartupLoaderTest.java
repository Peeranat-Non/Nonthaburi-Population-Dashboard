package com.group3.nonthaburi.population.service;

import com.group3.nonthaburi.population.model.PopulationRecord;
import com.group3.nonthaburi.population.repository.InMemoryPopulationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PopulationStartupLoaderTest {
    private InMemoryPopulationRepository repository;
    private PopulationDataProvider dataProvider;
    private PopulationService populationService;

    @BeforeEach
    void setUp() {
        repository = new InMemoryPopulationRepository();
        dataProvider = mock(PopulationDataProvider.class);
        populationService = new PopulationService(repository, dataProvider);
    }

    @Test
    void automaticLoadTransitionsFromLoadingToReadyAndStoresRecords() {
        PopulationRecord record = record();
        when(dataProvider.load()).thenReturn(new PopulationDataProvider.LoadResult(List.of(record), false));
        PopulationStartupLoader loader = new PopulationStartupLoader(populationService, 0);

        assertEquals(PopulationService.LoadState.LOADING, populationService.loadStatus().state());

        loader.loadWithRetries();

        assertEquals(PopulationService.LoadState.READY, populationService.loadStatus().state());
        assertNotNull(populationService.loadStatus().lastSuccessfulLoad());
        assertEquals(1, repository.findAll().size());
    }

    @Test
    void automaticLoadRetriesAtMostThreeTimesThenReportsFailure() {
        when(dataProvider.load()).thenThrow(new IllegalStateException("API unavailable"));
        PopulationStartupLoader loader = new PopulationStartupLoader(populationService, 0);

        loader.loadWithRetries();

        verify(dataProvider, times(3)).load();
        assertEquals(PopulationService.LoadState.FAILED, populationService.loadStatus().state());
        assertEquals("API unavailable", populationService.loadStatus().lastError());
    }

    @Test
    void automaticLoadUsesSnapshotWithoutRetryingTheBlockedApi() {
        when(dataProvider.load()).thenReturn(
                new PopulationDataProvider.LoadResult(List.of(record()), false, "HTTP 403", true));
        PopulationStartupLoader loader = new PopulationStartupLoader(populationService, 0);

        loader.loadWithRetries();

        verify(dataProvider, times(1)).load();
        assertEquals(PopulationService.LoadState.FAILED, populationService.loadStatus().state());
        assertEquals("HTTP 403", populationService.loadStatus().lastError());
        assertTrue(populationService.isUsingSnapshotData());
        assertEquals(1, repository.findAll().size());
    }

    private PopulationRecord record() {
        return new PopulationRecord(
                0, "2568", "นนทบุรี", "ในเขตปกครอง", "พื้นที่ A",
                "อำเภอเมือง", "อายุ 1 ปี", "ชาย", 10);
    }
}
