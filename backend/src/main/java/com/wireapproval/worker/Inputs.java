package com.wireapproval.worker;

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

    @SuppressWarnings("unchecked")
    public static Map<String, Object> error(Map<String, Object> input) {
        Object value = input == null ? null : input.get("error");
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of("Error", "UnknownError", "Cause", "Workflow reached quarantine without a structured error.");
        }
        return (Map<String, Object>) map;
    }
}
