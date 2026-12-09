package com.group3.nonthaburi.population.controller;

import com.group3.nonthaburi.population.model.PopulationRecord;
import com.group3.nonthaburi.population.repository.InMemoryPopulationRepository;
import com.group3.nonthaburi.population.service.PopulationDataProvider;
import com.group3.nonthaburi.population.service.PopulationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class PopulationDemoModeTest {
    private InMemoryPopulationRepository repository;
    private PopulationDataProvider dataProvider;
    private PopulationService populationService;

    @BeforeEach
    void setUp() {
        repository = new InMemoryPopulationRepository();
        dataProvider = mock(PopulationDataProvider.class);
        populationService = new PopulationService(repository, dataProvider);
        repository.replaceAll(List.of(record("2567", 10)));
    }

    @Test
    void demoModeRejectsEveryMutationWithoutChangingData() throws Exception {
        List<PopulationRecord> before = repository.findAll();
        MockMvc mockMvc = demoMvc();

        mockMvc.perform(post("/clear"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/records")
                        .param("year", "2568")
                        .param("province", "นนทบุรี")
                        .param("area", "พื้นที่ A")
                        .param("district", "อำเภอเมือง")
                        .param("age", "อายุ 20 ปี")
                        .param("sex", "ชาย")
                        .param("count", "5"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/records/1/delete"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/reload"))
                .andExpect(status().isForbidden());

        assertEquals(before, repository.findAll());
        verifyNoInteractions(dataProvider);
    }

    @Test
    void demoModeRejectsReloadWhenLoadStatusIsReady() throws Exception {
        when(dataProvider.load()).thenReturn(
                new PopulationDataProvider.LoadResult(List.of(record("2568", 15)), false));
        populationService.reload();
        List<PopulationRecord> before = repository.findAll();

        demoMvc().perform(post("/reload"))
                .andExpect(status().isForbidden());

        assertEquals(before, repository.findAll());
        assertEquals(PopulationService.LoadState.READY, populationService.loadStatus().state());
        verify(dataProvider, times(1)).load();
    }

    @Test
    void demoModeAllowsRetryOnlyAfterLoadFailure() throws Exception {
        PopulationRecord reloaded = record("2568", 25);
        when(dataProvider.load()).thenReturn(
                new PopulationDataProvider.LoadResult(List.of(record("2567", 10)), true, "API unavailable"),
                new PopulationDataProvider.LoadResult(List.of(reloaded), false));
        populationService.reload();
        assertEquals(PopulationService.LoadState.FAILED, populationService.loadStatus().state());

        demoMvc().perform(post("/reload"))
                .andExpect(status().is3xxRedirection());

        assertEquals(PopulationService.LoadState.READY, populationService.loadStatus().state());
        assertEquals(List.of(reloaded.withId(1)), repository.findAll());
        verify(dataProvider, times(2)).load();
    }

    @Test
    void demoModeKeepsGetEndpointsAvailable() throws Exception {
        MockMvc mockMvc = demoMvc();

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("demoMode", true));
        mockMvc.perform(get("/export.csv"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/stats/pyramid"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/stats/trend"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk());
    }

    @Test
    void disablingDemoModePreservesMutationEndpoints() throws Exception {
        MockMvc mockMvc = standaloneSetup(new PopulationController(populationService, false)).build();

        mockMvc.perform(post("/clear"))
                .andExpect(status().is3xxRedirection());
        assertEquals(0, repository.findAll().size());

        mockMvc.perform(post("/records")
                        .param("year", "2568")
                        .param("province", "นนทบุรี")
                        .param("area", "พื้นที่ A")
                        .param("district", "อำเภอเมือง")
                        .param("age", "อายุ 20 ปี")
                        .param("sex", "ชาย")
                        .param("count", "5"))
                .andExpect(status().is3xxRedirection());
        long addedId = repository.findAll().get(0).id();

        mockMvc.perform(post("/records/{id}/delete", addedId))
                .andExpect(status().is3xxRedirection());
        assertEquals(0, repository.findAll().size());

        when(dataProvider.load()).thenReturn(
                new PopulationDataProvider.LoadResult(List.of(record("2568", 25)), false));
        mockMvc.perform(post("/reload"))
                .andExpect(status().is3xxRedirection());
        assertEquals(25, repository.findAll().get(0).count());
    }

    private MockMvc demoMvc() {
        return standaloneSetup(
                new PopulationController(populationService, true),
                new StatsController(populationService),
                new HealthController())
                .build();
    }

    private PopulationRecord record(String year, long count) {
        return new PopulationRecord(
                0, year, "นนทบุรี", "ในเขตปกครอง", "พื้นที่ A",
                "อำเภอเมือง", "อายุ 20 ปี", "ชาย", count);
    }
}
