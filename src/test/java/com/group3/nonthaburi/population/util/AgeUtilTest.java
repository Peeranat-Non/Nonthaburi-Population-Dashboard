package com.group3.nonthaburi.population.util;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgeUtilTest {

    @ParameterizedTest
    @CsvSource({
            "อายุ 0 ปี, 0",
            "อายุน้อยกว่า 1 ปี, 0",
            "อายุ 1 ปี, 1",
            "อายุ 4 ปี, 4",
            "อายุ 5 ปี, 5",
            "อายุ 14 ปี, 14",
            "อายุ 15 ปี, 15",
            "อายุ 59 ปี, 59",
            "อายุ 60 ปี, 60",
            "อายุ 85 ปี, 85",
            "อายุ 100 ปี, 100",
            "100 ปีขึ้นไป, 100",
            "อายุ 100 ปีขึ้นไป, 100",
            "อายุมากกว่า 100 ปี, 101"
    })
    void parsesSupportedAgeLabels(String label, int expectedAge) {
        assertEquals(expectedAge, AgeUtil.parseAge(label));
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0-4",
            "4, 0-4",
            "5, 5-9",
            "14, 10-14",
            "15, 15-19",
            "59, 55-59",
            "60, 60-64",
            "85, 85+",
            "101, 85+"
    })
    void groupsAgesIntoFiveYearBands(String age, String expectedGroup) {
        assertEquals(expectedGroup, AgeUtil.toAgeGroup(Integer.parseInt(age)));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"เกิดปีจันทรคติ", "ไม่ระบุ", "ข้อความแปลก", "", "อายุ 2147483648 ปี"})
    void returnsMinusOneForUnparseableValues(String value) {
        assertEquals(-1, AgeUtil.parseAge(value));
    }

    @Test
    void rejectsNegativeAgeGroups() {
        assertThrows(IllegalArgumentException.class, () -> AgeUtil.toAgeGroup(-1));
    }

    @Test
    void lifeStagesExposeTheirRangesAndThaiLabels() {
        assertTrue(LifeStage.CHILD.contains(0));
        assertTrue(LifeStage.CHILD.contains(14));
        assertFalse(LifeStage.CHILD.contains(15));
        assertTrue(LifeStage.WORKING.contains(15));
        assertTrue(LifeStage.WORKING.contains(59));
        assertTrue(LifeStage.ELDERLY.contains(60));
        assertEquals("เด็ก", LifeStage.CHILD.label());
        assertEquals("วัยทำงาน", LifeStage.WORKING.label());
        assertEquals("ผู้สูงอายุ", LifeStage.ELDERLY.label());
    }
}
