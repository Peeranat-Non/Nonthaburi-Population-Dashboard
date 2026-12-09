package com.group3.nonthaburi.population.service;

import com.group3.nonthaburi.population.model.DashboardView;
import com.group3.nonthaburi.population.model.DistrictPopulationSummary;
import com.group3.nonthaburi.population.model.PopulationFilter;
import com.group3.nonthaburi.population.model.PopulationRecord;
import com.group3.nonthaburi.population.repository.PopulationRepository;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PopulationService {
    private final PopulationRepository repository;
    private final PopulationDataProvider dataProvider;

    public PopulationService(PopulationRepository repository, PopulationDataProvider dataProvider) {
        this.repository = repository;
        this.dataProvider = dataProvider;
    }

    public void initialize() {
        if (repository.findAll().isEmpty()) {
            reload();
        }
    }

    public PopulationDataProvider.LoadResult reload() {
        PopulationDataProvider.LoadResult result = dataProvider.load();
        repository.replaceAll(result.records());
        return result;
    }

    public void clear() {
        repository.deleteAll();
    }

    public PopulationRecord add(String year, String province, String area, String district,
                                String age, String sex, long count) {
        PopulationRecord record = new PopulationRecord(
                0, year, province, "-", area, district, age, sex, count);
        return repository.save(record);
    }

    public boolean delete(long id) {
        return repository.deleteById(id);
    }

    public DashboardView dashboard(PopulationFilter filter) {
        List<PopulationRecord> filtered = repository.findAll().stream()
                .filter(record -> matches(record, filter))
                .toList();
        long male = sumForSex(filtered, "ชาย");
        long female = sumForSex(filtered, "หญิง");
        long population = male + female;

        Map<String, long[]> totalsByDistrict = filtered.stream().collect(Collectors.toMap(
                PopulationRecord::district,
                record -> new long[]{isMale(record) ? record.count() : 0, isFemale(record) ? record.count() : 0},
                (left, right) -> new long[]{left[0] + right[0], left[1] + right[1]}));

        List<DistrictPopulationSummary> summaries = totalsByDistrict.entrySet().stream()
                .map(entry -> {
                    long districtMale = entry.getValue()[0];
                    long districtFemale = entry.getValue()[1];
                    long total = districtMale + districtFemale;
                    double malePercent = total == 0 ? 0 : districtMale * 100.0 / total;
                    return new DistrictPopulationSummary(
                            entry.getKey(), districtMale, districtFemale, total, malePercent, 100 - malePercent);
                })
                .sorted(Comparator.comparingLong(DistrictPopulationSummary::total).reversed())
                .limit(7)
                .toList();

        int displayCount = filter.limit() == -1 ? filtered.size() : Math.min(filter.limit(), filtered.size());
        double malePercent = population == 0 ? 0 : male * 100.0 / population;
        return new DashboardView(
                filtered.subList(0, displayCount),
                filtered.size(),
                male,
                female,
                filtered.stream().map(PopulationRecord::district).distinct().count(),
                malePercent,
                summaries);
    }

    public List<String> years() {
        return distinctValues(PopulationRecord::year);
    }

    public List<String> districts() {
        return distinctValues(PopulationRecord::district);
    }

    public List<String> areas(String district) {
        return repository.findAll().stream()
                .filter(record -> PopulationFilter.ALL.equals(district) || record.district().equals(district))
                .map(PopulationRecord::area)
                .collect(Collectors.toCollection(TreeSet::new))
                .stream()
                .toList();
    }

    public String exportCsv(PopulationFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFFปี,จังหวัด,เขตปกครอง,พื้นที่,อำเภอ,อายุ,เพศ,จำนวน\r\n");
        repository.findAll().stream()
                .filter(record -> matches(record, filter))
                .forEach(record -> csv.append(csvRow(record)).append("\r\n"));
        return csv.toString();
    }

    private List<String> distinctValues(Function<PopulationRecord, String> extractor) {
        return repository.findAll().stream().map(extractor).collect(Collectors.toCollection(TreeSet::new))
                .stream().toList();
    }

    private boolean matches(PopulationRecord record, PopulationFilter filter) {
        if (!PopulationFilter.ALL.equals(filter.year()) && !record.year().equals(filter.year())) return false;
        if (!PopulationFilter.ALL.equals(filter.district()) && !record.district().equals(filter.district())) return false;
        if (!PopulationFilter.ALL.equals(filter.area()) && !record.area().equals(filter.area())) return false;
        if (!PopulationFilter.ALL.equals(filter.sex()) && !record.sex().equals(filter.sex())) return false;
        if (!filter.query().isBlank()) {
            String query = filter.query().toLowerCase();
            return record.district().toLowerCase().contains(query)
                    || record.area().toLowerCase().contains(query)
                    || record.age().toLowerCase().contains(query)
                    || record.sex().toLowerCase().contains(query);
        }
        return true;
    }

    private long sumForSex(List<PopulationRecord> records, String sex) {
        return records.stream().filter(record -> record.sex().equals(sex)).mapToLong(PopulationRecord::count).sum();
    }

    private boolean isMale(PopulationRecord record) {
        return record.sex().equals("ชาย");
    }

    private boolean isFemale(PopulationRecord record) {
        return record.sex().equals("หญิง");
    }

    private String csvRow(PopulationRecord record) {
        return List.of(record.year(), record.province(), record.zone(), record.area(),
                        record.district(), record.age(), record.sex(), Long.toString(record.count()))
                .stream()
                .map(this::escapeCsv)
                .collect(Collectors.joining(","));
    }

    private String escapeCsv(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
