package com.group3.nonthaburi.population.model;

public record PopulationRecord(
        long id,
        String year,
        String province,
        String zone,
        String area,
        String district,
        String age,
        String sex,
        long count) {

    public PopulationRecord {
        year = requireText(year, "ปี");
        province = requireText(province, "จังหวัด");
        zone = requireText(zone, "เขตปกครอง");
        area = requireText(area, "พื้นที่");
        district = requireText(district, "อำเภอ");
        age = requireText(age, "ช่วงอายุ");
        sex = requireText(sex, "เพศ");
        if (count < 0) {
            throw new IllegalArgumentException("จำนวนประชากรต้องไม่เป็นค่าติดลบ");
        }
    }

    public PopulationRecord withId(long newId) {
        return new PopulationRecord(newId, year, province, zone, area, district, age, sex, count);
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("กรุณาระบุ" + fieldName);
        }
        return value.trim();
    }
}
