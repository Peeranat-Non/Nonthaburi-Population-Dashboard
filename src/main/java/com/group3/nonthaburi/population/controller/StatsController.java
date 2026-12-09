package com.group3.nonthaburi.population.controller;

import com.group3.nonthaburi.population.model.PyramidResponse;
import com.group3.nonthaburi.population.model.TrendResponse;
import com.group3.nonthaburi.population.service.PopulationService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/stats")
public class StatsController {
    private final PopulationService populationService;

    public StatsController(PopulationService populationService) {
        this.populationService = populationService;
    }

    @GetMapping("/pyramid")
    public PyramidResponse pyramid(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) String district) {
        try {
            return populationService.populationPyramid(year, district);
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, exception.getMessage(), exception);
        }
    }

    @GetMapping("/trend")
    public TrendResponse trend(@RequestParam(required = false) String district) {
        return populationService.populationTrend(district);
    }
}
