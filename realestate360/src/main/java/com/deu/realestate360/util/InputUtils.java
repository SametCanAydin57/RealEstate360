package com.deu.realestate360.util;



public final class InputUtils {

    private InputUtils() {}

    public static String emptyToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    public static String requiredText(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Required fields cannot be left blank.");
        }
        return value.trim();
    }
}
