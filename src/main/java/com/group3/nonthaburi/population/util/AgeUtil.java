package com.group3.nonthaburi.population.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AgeUtil {
    private static final Pattern UNDER_ONE_YEAR =
            Pattern.compile("^(?:อายุ)?น้อยกว่า\\s*1\\s*ปี$");
    private static final Pattern OVER_ONE_HUNDRED_YEARS =
            Pattern.compile("^(?:อายุ\\s*)?มากกว่า\\s*100\\s*ปี$");
    private static final Pattern AGE_IN_YEARS =
            Pattern.compile("^(?:อายุ\\s*)?(\\d+)\\s*ปี(?:\\s*ขึ้นไป)?$");

    private AgeUtil() {
    }

    public static int parseAge(String value) {
        if (value == null) {
            return -1;
        }

        String normalized = value.trim();
        if (UNDER_ONE_YEAR.matcher(normalized).matches()) {
            return 0;
        }
        if (OVER_ONE_HUNDRED_YEARS.matcher(normalized).matches()) {
            return 101;
        }

        Matcher ageMatcher = AGE_IN_YEARS.matcher(normalized);
        if (!ageMatcher.matches()) {
            return -1;
        }
        try {
            return Integer.parseInt(ageMatcher.group(1));
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    public static String toAgeGroup(int age) {
        if (age < 0) {
            throw new IllegalArgumentException("Age must not be negative.");
        }
        if (age >= 85) {
            return "85+";
        }
        int groupStart = age / 5 * 5;
        return groupStart + "-" + (groupStart + 4);
    }
}
