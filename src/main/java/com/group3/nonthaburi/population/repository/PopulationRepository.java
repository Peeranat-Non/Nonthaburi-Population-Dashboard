package com.group3.nonthaburi.population.repository;

import com.group3.nonthaburi.population.model.PopulationRecord;

import java.util.List;
import java.util.Optional;

public interface PopulationRepository {
    List<PopulationRecord> findAll();

    void replaceAll(List<PopulationRecord> records);

    PopulationRecord save(PopulationRecord record);

    boolean deleteById(long id);

    void deleteAll();

    Optional<PopulationRecord> findById(long id);
}
