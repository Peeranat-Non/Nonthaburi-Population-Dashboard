package com.group3.nonthaburi.population.repository;

import com.group3.nonthaburi.population.model.PopulationRecord;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

@Repository
public class InMemoryPopulationRepository implements PopulationRepository {
    private final List<PopulationRecord> records = new ArrayList<>();
    private final AtomicLong nextId = new AtomicLong(1);

    @Override
    public synchronized List<PopulationRecord> findAll() {
        return List.copyOf(records);
    }

    @Override
    public synchronized void replaceAll(List<PopulationRecord> newRecords) {
        records.clear();
        nextId.set(1);
        newRecords.forEach(record -> records.add(record.withId(nextId.getAndIncrement())));
    }

    @Override
    public synchronized PopulationRecord save(PopulationRecord record) {
        PopulationRecord saved = record.withId(nextId.getAndIncrement());
        records.add(saved);
        return saved;
    }

    @Override
    public synchronized boolean deleteById(long id) {
        return records.removeIf(record -> record.id() == id);
    }

    @Override
    public synchronized void deleteAll() {
        records.clear();
    }

    @Override
    public synchronized Optional<PopulationRecord> findById(long id) {
        return records.stream().filter(record -> record.id() == id).findFirst();
    }
}
