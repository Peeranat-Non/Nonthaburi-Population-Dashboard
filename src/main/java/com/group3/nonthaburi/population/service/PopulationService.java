package com.group3.nonthaburi.population.service;

import com.group3.nonthaburi.population.model.DashboardView;
import com.group3.nonthaburi.population.model.DistrictPopulationSummary;
import com.group3.nonthaburi.population.model.PaginationView;
import com.group3.nonthaburi.population.model.PopulationFilter;
import com.group3.nonthaburi.population.model.PopulationRecord;
import com.group3.nonthaburi.population.model.PyramidResponse;
import com.group3.nonthaburi.population.model.TrendResponse;
import com.group3.nonthaburi.population.repository.PopulationRepository;
import com.group3.nonthaburi.population.util.AgeUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@Service
public class PopulationService {
    private static final Logger log = LoggerFactory.getLogger(PopulationService.class);
    private static final String UNPARSEABLE_AGE_GROUP = "ไม่สามารถระบุอายุ";
    private static final List<String> PYRAMID_AGE_GROUPS = IntStream.rangeClosed(0, 17)
            .mapToObj(index -> AgeUtil.toAgeGroup(index * 5))
            .toList();

    private final PopulationRepository repository;
    private final PopulationDataProvider dataProvider;
    private final AtomicBoolean usingSnapshotData = new AtomicBoolean();
    private final AtomicReference<LoadStatus> loadStatus = new AtomicReference<>(
            new LoadStatus(LoadState.LOADING, null, null));

    public PopulationService(PopulationRepository repository, PopulationDataProvider dataProvider) {
        this.repository = repository;
        this.dataProvider = dataProvider;
    }

    public PopulationDataProvider.LoadResult reload() {
        markLoading();
        try {
            PopulationDataProvider.LoadResult result = dataProvider.load();
            usingSnapshotData.set(result.usedSnapshotData());
            List<PopulationRecord> normalizedRecords = result.records().stream()
                    .map(this::normalizeZone)
                    .toList();
            repository.replaceAll(normalizedRecords);
            normalizedRecords.stream()
                    .map(PopulationRecord::year)
                    .distinct()
                    .forEach(this::groupByAge);

            if (result.usedSampleData() || result.usedSnapshotData()) {
                markFailed(result.errorMessage() == null
                        ? "Population API failed; fallback data is in use."
                        : result.errorMessage());
            } else {
                markReady();
            }
            return new PopulationDataProvider.LoadResult(
                    normalizedRecords, result.usedSampleData(), result.errorMessage(), result.usedSnapshotData());
        } catch (RuntimeException exception) {
            markFailed(errorMessage(exception));
            throw exception;
        }
    }

    public synchronized Optional<PopulationDataProvider.LoadResult> reloadIfFailed() {
        if (loadStatus.get().state() != LoadState.FAILED) {
            return Optional.empty();
        }
        return Optional.of(reload());
    }

    public LoadStatus loadStatus() {
        return loadStatus.get();
    }

    public boolean isUsingSnapshotData() {
        return usingSnapshotData.get();
    }

    void markLoading() {
        loadStatus.updateAndGet(current ->
                new LoadStatus(LoadState.LOADING, current.lastSuccessfulLoad(), current.lastError()));
    }

    void markFailed(String message) {
        loadStatus.updateAndGet(current ->
                new LoadStatus(LoadState.FAILED, current.lastSuccessfulLoad(), message));
    }

    private void markReady() {
        loadStatus.updateAndGet(current ->
                new LoadStatus(LoadState.READY, Instant.now(), current.lastError()));
    }

    private String errorMessage(RuntimeException exception) {
        return exception.getMessage() == null ? exception.toString() : exception.getMessage();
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
        return dashboard(filter, "1");
    }

    public DashboardView dashboard(PopulationFilter filter, String requestedPage) {
        List<PopulationRecord> allRecords = repository.findAll();
        List<PopulationRecord> tableRows = allRecords.stream()
                .filter(record -> matches(record, filter))
                .toList();
        String metricYear = latestYear(allRecords);
        PopulationFilter metricFilter = new PopulationFilter(
                filter.query(), metricYear, filter.district(), filter.area(), filter.sex(), filter.limit());
        List<PopulationRecord> metricRows = allRecords.stream()
                .filter(record -> matches(record, metricFilter))
                .toList();
        long male = sumForSex(metricRows, "ชาย");
        long female = sumForSex(metricRows, "หญิง");
        long population = metricRows.stream().mapToLong(PopulationRecord::count).sum();

        Map<String, long[]> totalsByDistrict = metricRows.stream().collect(Collectors.toMap(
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

        PaginationView pagination = pagination(tableRows.size(), filter.limit(), requestedPage);
        int fromIndex = pagination.startRow() == 0 ? 0 : pagination.startRow() - 1;
        int toIndex = pagination.endRow();
        double malePercent = population == 0 ? 0 : male * 100.0 / population;
        return new DashboardView(
                tableRows.subList(fromIndex, toIndex),
                tableRows.size(),
                metricRows.size(),
                male,
                female,
                population,
                metricRows.stream().map(PopulationRecord::district).distinct().count(),
                malePercent,
                metricYear,
                summaries,
                pagination);
    }

    public int resolvePage(PopulationFilter filter, String requestedPage) {
        int totalRows = (int) repository.findAll().stream()
                .filter(record -> matches(record, filter))
                .count();
        return pagination(totalRows, filter.limit(), requestedPage).page();
    }

    public List<String> years() {
        return repository.findAll().stream()
                .map(PopulationRecord::year)
                .distinct()
                .sorted(Comparator.comparingInt(this::yearNumber).reversed())
                .toList();
    }

    public String latestYear() {
        return latestYear(repository.findAll());
    }

    public String sourceApiUrl() {
        return dataProvider.apiUrl();
    }

    public AgeGroupingResult groupByAge(String year) {
        List<PopulationRecord> records = repository.findAll().stream()
                .filter(record -> record.year().equals(year))
                .toList();
        Map<String, Long> countsByAgeGroup = new LinkedHashMap<>();
        int unparseableRows = 0;
        long unparseablePopulation = 0;

        for (PopulationRecord record : records) {
            int age = AgeUtil.parseAge(record.age());
            if (age < 0) {
                unparseableRows++;
                unparseablePopulation += record.count();
                countsByAgeGroup.merge(UNPARSEABLE_AGE_GROUP, record.count(), Long::sum);
            } else {
                countsByAgeGroup.merge(AgeUtil.toAgeGroup(age), record.count(), Long::sum);
            }
        }

        if (unparseableRows > 0) {
            log.warn("Could not parse age for {} rows (population count={}) in year {}; "
                            + "included in the '{}' group.",
                    unparseableRows, unparseablePopulation, year, UNPARSEABLE_AGE_GROUP);
        }
        return new AgeGroupingResult(countsByAgeGroup, unparseableRows, unparseablePopulation);
    }

    public PyramidResponse populationPyramid(Integer requestedYear, String district) {
        List<PopulationRecord> allRecords = repository.findAll();
        String selectedYear = requestedYear == null
                ? latestYear(allRecords)
                : Integer.toString(requestedYear);
        int responseYear = yearNumber(selectedYear);
        if (responseYear == Integer.MIN_VALUE) {
            throw new IllegalStateException("No population year is available for the pyramid.");
        }

        String selectedDistrict = district == null ? PopulationFilter.ALL : district.trim();
        Map<String, Map<String, Long>> countsByAgeAndSex = allRecords.stream()
                .filter(record -> record.year().equals(selectedYear))
                .filter(record -> PopulationFilter.ALL.equals(selectedDistrict)
                        || selectedDistrict.isBlank()
                        || record.district().equals(selectedDistrict))
                .collect(Collectors.groupingBy(
                        this::pyramidAgeGroup,
                        LinkedHashMap::new,
                        Collectors.groupingBy(
                                PopulationRecord::sex,
                                LinkedHashMap::new,
                                Collectors.summingLong(PopulationRecord::count))));

        List<String> groups = Stream.concat(
                PYRAMID_AGE_GROUPS.stream(),
                Stream.of(UNPARSEABLE_AGE_GROUP))
                .toList();
        List<Long> male = groups.stream()
                .map(group -> countsByAgeAndSex.getOrDefault(group, Map.of()).getOrDefault("ชาย", 0L))
                .toList();
        List<Long> female = groups.stream()
                .map(group -> countsByAgeAndSex.getOrDefault(group, Map.of()).getOrDefault("หญิง", 0L))
                .toList();
        return new PyramidResponse(responseYear, groups, male, female);
    }

    public TrendResponse populationTrend(String district) {
        String selectedDistrict = district == null ? PopulationFilter.ALL : district.trim();
        Map<String, List<PopulationRecord>> recordsByYear = repository.findAll().stream()
                .filter(record -> PopulationFilter.ALL.equals(selectedDistrict)
                        || selectedDistrict.isBlank()
                        || record.district().equals(selectedDistrict))
                .collect(Collectors.groupingBy(PopulationRecord::year));

        List<String> yearNames = recordsByYear.keySet().stream()
                .sorted(Comparator.comparingInt(this::yearNumber))
                .toList();
        List<Integer> years = yearNames.stream().map(Integer::parseInt).toList();
        List<Long> population = yearNames.stream()
                .map(year -> recordsByYear.get(year).stream().mapToLong(PopulationRecord::count).sum())
                .toList();
        List<Double> elderlyPercent = yearNames.stream()
                .map(year -> {
                    List<PopulationRecord> records = recordsByYear.get(year);
                    long totalPopulation = records.stream().mapToLong(PopulationRecord::count).sum();
                    long elderlyPopulation = records.stream()
                            .filter(record -> AgeUtil.parseAge(record.age()) >= 60)
                            .mapToLong(PopulationRecord::count)
                            .sum();
                    return totalPopulation == 0 ? 0.0 : elderlyPopulation * 100.0 / totalPopulation;
                })
                .toList();
        return new TrendResponse(years, population, elderlyPercent);
    }

    public List<String> districts() {
        return distinctValues(PopulationRecord::district);
    }

    public List<String> areas(String district) {
        return repository.findAll().stream()
                .filter(record -> PopulationFilter.ALL.equals(district) || record.district().equals(district))
                .map(PopulationRecord::area)
                .distinct()
                .sorted()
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
        return repository.findAll().stream().map(extractor).distinct().sorted().toList();
    }

    private String latestYear(List<PopulationRecord> records) {
        return records.stream()
                .map(PopulationRecord::year)
                .max(Comparator.comparingInt(this::yearNumber))
                .orElse(PopulationFilter.ALL);
    }

    private int yearNumber(String year) {
        try {
            return Integer.parseInt(year);
        } catch (NumberFormatException exception) {
            return Integer.MIN_VALUE;
        }
    }

    private PaginationView pagination(int totalRows, int limit, String requestedPage) {
        int totalPages = Math.max(1, (int) ((totalRows + (long) limit - 1) / limit));
        int page = parsePage(requestedPage);
        page = Math.max(1, Math.min(page, totalPages));
        int startRow = totalRows == 0 ? 0 : (page - 1) * limit + 1;
        int endRow = (int) Math.min((long) page * limit, totalRows);
        return new PaginationView(
                page, totalPages, totalRows, limit, startRow, endRow, pageItems(page, totalPages));
    }

    private int parsePage(String requestedPage) {
        if (requestedPage == null) {
            return 1;
        }
        try {
            BigInteger page = new BigInteger(requestedPage);
            return page.max(BigInteger.ONE).min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
        } catch (NumberFormatException exception) {
            return 1;
        }
    }

    private List<PaginationView.PageItem> pageItems(int page, int totalPages) {
        if (totalPages <= 7) {
            return IntStream.rangeClosed(1, totalPages)
                    .mapToObj(PaginationView.PageItem::new)
                    .toList();
        }

        List<PaginationView.PageItem> items = new ArrayList<>();
        items.add(new PaginationView.PageItem(1));
        int firstVisiblePage = Math.max(2, page - 2);
        int lastVisiblePage = Math.min(totalPages - 1, page + 2);
        if (firstVisiblePage > 2) {
            items.add(PaginationView.PageItem.ellipsis());
        }
        for (int currentPage = firstVisiblePage; currentPage <= lastVisiblePage; currentPage++) {
            items.add(new PaginationView.PageItem(currentPage));
        }
        if (lastVisiblePage < totalPages - 1) {
            items.add(PaginationView.PageItem.ellipsis());
        }
        items.add(new PaginationView.PageItem(totalPages));
        return List.copyOf(items);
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

    private String pyramidAgeGroup(PopulationRecord record) {
        int age = AgeUtil.parseAge(record.age());
        return age < 0 ? UNPARSEABLE_AGE_GROUP : AgeUtil.toAgeGroup(age);
    }

    private PopulationRecord normalizeZone(PopulationRecord record) {
        String zone = switch (record.zone()) {
            case "ในเขตการปกครอง" -> "ในเขตปกครอง";
            case "นอกเขตการปกครอง" -> "นอกเขตปกครอง";
            default -> record.zone();
        };
        return new PopulationRecord(record.id(), record.year(), record.province(), zone, record.area(),
                record.district(), record.age(), record.sex(), record.count());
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

    public record AgeGroupingResult(
            Map<String, Long> populationByAgeGroup,
            int unparseableRows,
            long unparseablePopulation) {

        public AgeGroupingResult {
            populationByAgeGroup = Collections.unmodifiableMap(new LinkedHashMap<>(populationByAgeGroup));
        }

        public long totalPopulation() {
            return populationByAgeGroup.values().stream().mapToLong(Long::longValue).sum();
        }
    }

    public enum LoadState {
        LOADING,
        READY,
        FAILED
    }

    public record LoadStatus(LoadState state, Instant lastSuccessfulLoad, String lastError) {
    }
}
