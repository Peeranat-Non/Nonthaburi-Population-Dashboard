package com.group3.nonthaburi.population.util;

public enum LifeStage {
    CHILD(0, 14, "เด็ก"),
    WORKING(15, 59, "วัยทำงาน"),
    ELDERLY(60, Integer.MAX_VALUE, "ผู้สูงอายุ");

    private final int minimumAge;
    private final int maximumAge;
    private final String label;

    LifeStage(int minimumAge, int maximumAge, String label) {
        this.minimumAge = minimumAge;
        this.maximumAge = maximumAge;
        this.label = label;
    }

    public int minimumAge() {
        return minimumAge;
    }

    public int maximumAge() {
        return maximumAge;
    }

    public String label() {
        return label;
    }

    public boolean contains(int age) {
        return age >= minimumAge && age <= maximumAge;
    }
}
