package com.wireapproval.features.transfers.v2.worker;

import java.util.Map;

public final class Inputs {
    private Inputs() {
    }

    public static String required(Map<String, Object> input, String key) {
        Object value = input == null ? null : input.get(key);
        if (value == null || value.toString().isBlank()) {
            throw new IllegalArgumentException("Missing " + key + ".");
        }
        return value.toString();
    }

    public static String errorName(Map<String, Object> input, String fallback) {
        if (input == null || !(input.get("error") instanceof Map<?, ?> map)) {
            return fallback;
        }
        Object value = map.get("Error");
        return value == null ? fallback : value.toString();
    }

    public static String errorCause(Map<String, Object> input, String fallback) {
        if (input == null || !(input.get("error") instanceof Map<?, ?> map)) {
            return fallback;
        }
        Object value = map.get("Cause");
        return value == null ? fallback : value.toString();
    }
}
