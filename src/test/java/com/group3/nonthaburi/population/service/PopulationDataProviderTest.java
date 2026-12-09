package com.group3.nonthaburi.population.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class PopulationDataProviderTest {
    private static final String API_URL = "https://example.test/population";

    @Test
    void apiFailureLoadsBundledSnapshotInsteadOfSampleData() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PopulationDataProvider provider = new PopulationDataProvider(
                builder.build(), new ObjectMapper(), API_URL);
        server.expect(requestTo(API_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.FORBIDDEN).body("blocked"));

        PopulationDataProvider.LoadResult result = provider.load();

        assertTrue(result.usedSnapshotData());
        assertFalse(result.usedSampleData());
        assertEquals("Population API request failed: HTTP 403", result.errorMessage());
        assertTrue(result.records().size() > 5);
        assertEquals("2566", result.records().get(0).year());
        server.verify();
    }

    @Test
    void apiRecordsArePreferredWhenTheApiIsAvailable() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PopulationDataProvider provider = new PopulationDataProvider(
                builder.build(), new ObjectMapper(), API_URL);
        server.expect(requestTo(API_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.OK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                        {"success":true,"result":{"records":[
                          {"ปี":2568,"จังหวัด":"นนทบุรี","เขตปกครอง":"ในเขตปกครอง",
                           "พื้นที่":"พื้นที่ทดสอบ","อำเภอ":"อำเภอเมือง","อายุ":"อายุ 1 ปี",
                           "เพศ":"ชาย","จำนวน":123}
                        ]}}
                        """));

        PopulationDataProvider.LoadResult result = provider.load();

        assertFalse(result.usedSnapshotData());
        assertFalse(result.usedSampleData());
        assertEquals(1, result.records().size());
        assertEquals(123, result.records().get(0).count());
        server.verify();
    }
}
