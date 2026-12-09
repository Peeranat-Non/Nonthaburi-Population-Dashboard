package com.group3.nonthaburi.population.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class PopulationDataProviderContextTest {
    @Autowired
    private PopulationDataProvider populationDataProvider;

    @Test
    void springCanConstructPopulationDataProvider() {
        assertNotNull(populationDataProvider);
    }
}
