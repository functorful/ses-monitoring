package com.functorful.sesmonitoring.util;

public final class TextTruncator {

    public static final String TRUNCATION_MARKER = "…";

    private TextTruncator() {
    }

    public static String truncate(String value, int maxLength) {
        if (maxLength < TRUNCATION_MARKER.length()) {
            throw new IllegalArgumentException("maxLength must be at least " + TRUNCATION_MARKER.length());
        }
        if (value.length() <= maxLength) {
            return value;
        }

        int cut = maxLength - TRUNCATION_MARKER.length();
        if (cut > 0 && Character.isHighSurrogate(value.charAt(cut - 1))) {
            cut--;
        }
        return value.substring(0, cut) + TRUNCATION_MARKER;
    }
}
