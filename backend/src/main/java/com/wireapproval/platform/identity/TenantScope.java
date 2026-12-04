package com.wireapproval.platform.identity;

import java.util.Optional;

/**
 * Request-scoped tenant holder for persistence isolation without repository signature churn.
 */
public final class TenantScope {
    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TenantScope() {
    }

    public static void set(String tenantId) {
        CURRENT.set(tenantId);
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static Optional<String> current() {
        String tenantId = CURRENT.get();
        if (tenantId == null || tenantId.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(tenantId);
    }

    public static String require() {
        return current().orElseThrow(() -> new IllegalStateException("Tenant scope is not set."));
    }
}