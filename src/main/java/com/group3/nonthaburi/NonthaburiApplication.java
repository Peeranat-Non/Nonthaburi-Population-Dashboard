package com.group3.nonthaburi;

import com.group3.nonthaburi.population.service.PopulationService;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class NonthaburiApplication {

    public static void main(String[] args) {
        SpringApplication.run(NonthaburiApplication.class, args);
    }

    @Bean
    ApplicationRunner initializePopulationData(PopulationService populationService) {
        return args -> populationService.initialize();
    }
}
