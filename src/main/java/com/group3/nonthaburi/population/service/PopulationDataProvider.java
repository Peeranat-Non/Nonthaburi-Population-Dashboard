package com.group3.nonthaburi.population.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.group3.nonthaburi.population.model.PopulationRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;

@Component
public class PopulationDataProvider {
    private static final Logger log = LoggerFactory.getLogger(PopulationDataProvider.class);
    private static final List<PopulationRecord> SAMPLE_RECORDS = List.of(
            sample("2566", "นอกเขตปกครอง", "อำเภอเมืองนนทบุรี", "อำเภอเมืองนนทบุรี", "อายุน้อยกว่า 1 ปี", "ชาย", 207),
            sample("2566", "นอกเขตปกครอง", "อำเภอเมืองนนทบุรี", "อำเภอเมืองนนทบุรี", "อายุน้อยกว่า 1 ปี", "หญิง", 195),
            sample("2566", "นอกเขตปกครอง", "อำเภอเมืองนนทบุรี", "อำเภอเมืองนนทบุรี", "อายุ 20 ปี", "ชาย", 350),
            sample("2567", "ในเขตปกครอง", "อำเภอบางกรวย", "อำเภอบางกรวย", "อายุ 30 ปี", "หญิง", 420),
            sample("2567", "ในเขตปกครอง", "อำเภอบางบัวทอง", "อำเภอบางบัวทอง", "อายุ 45 ปี", "ชาย", 512));

    private final RestClient restClient;
    private final String apiUrl;

    public PopulationDataProvider(
            RestClient.Builder restClientBuilder,
            @Value("${population.api.url:https://data.go.th/api/3/action/datastore_search?resource_id=731f29c0-be47-45b0-8a04-7629574c34ca&limit=20000}")
            String apiUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(10_000);
        requestFactory.setReadTimeout(30_000);
        this.restClient = restClientBuilder.requestFactory(requestFactory).build();
        this.apiUrl = apiUrl;
    }

    public LoadResult load() {
        try {
            JsonNode response = restClient.get()
                    .uri(apiUrl)
                    .header("Accept", "application/json")
                    .retrieve()
                    .body(JsonNode.class);
            List<PopulationRecord> records = parseRecords(response);
            if (!records.isEmpty()) {
                return new LoadResult(records, false, null);
            }
            String message = "Population API returned no usable records.";
            log.warn("{} Using sample data.", message);
            return new LoadResult(SAMPLE_RECORDS, true, message);
        } catch (RestClientException exception) {
            log.warn("Could not load population data from API; using sample data: {}", exception.getMessage());
            return new LoadResult(SAMPLE_RECORDS, true, exception.getMessage());
        }
    }

    public String apiUrl() {
        return apiUrl;
    }

    private List<PopulationRecord> parseRecords(JsonNode response) {
        JsonNode recordsNode = response == null ? null : response.path("result").path("records");
        if (!recordsNode.isArray()) {
            return List.of();
        }
        List<PopulationRecord> records = new ArrayList<>();
        for (JsonNode node : recordsNode) {
            String countValue = field(node, "จำนวน", "count", "TOTAL");
            try {
                String province = field(node, "จังหวัด", "province", "PROVINCE");
                if (province.equals("-") || province.equalsIgnoreCase("null")) {
                    province = "นนทบุรี";
                }
                records.add(new PopulationRecord(
                        0,
                        field(node, "ปี_ทศ", "ปี", "year", "YEAR"),
                        province,
                        field(node, "เขตการปกครอง", "เขตปกครอง", "zone"),
                        field(node, "พื้นที่", "area"),
                        field(node, "อำเภอ", "district"),
                        field(node, "อายุ", "age"),
                        field(node, "เพศ", "sex"),
                        Long.parseLong(countValue)));
            } catch (IllegalArgumentException exception) {
                log.debug("Skipping invalid population API record: {}", exception.getMessage());
            }
        }
        return records;
    }

    private String field(JsonNode record, String... names) {
        for (String name : names) {
            JsonNode value = record.get(name);
            if (value != null && !value.isNull()) {
                return value.asText().trim();
            }
        }
        return "-";
    }

    private static PopulationRecord sample(
            String year, String zone, String area, String district, String age, String sex, long count) {
        return new PopulationRecord(0, year, "นนทบุรี", zone, area, district, age, sex, count);
    }

    public record LoadResult(List<PopulationRecord> records, boolean usedSampleData, String errorMessage) {
        public LoadResult {
            records = List.copyOf(records);
        }

        public LoadResult(List<PopulationRecord> records, boolean usedSampleData) {
            this(records, usedSampleData, null);
        }
    }
}
