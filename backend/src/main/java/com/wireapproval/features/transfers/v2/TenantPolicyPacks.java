package com.wireapproval.features.transfers.v2;

import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * Tenant-scoped risk policy packs for transfers/v2. Unknown tenants fall back to Northstar defaults.
 */
public final class TenantPolicyPacks {
    private TenantPolicyPacks() {
    }

    public static RiskPolicy forTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            return northstar();
        }
        return switch (tenantId) {
            case "harbor" -> harbor();
            case "northstar" -> northstar();
            default -> northstar();
        };
    }

    /** Northstar: medium tier from $20k; high / callback from $100k. */
    public static RiskPolicy northstar() {
        return RiskPolicy.defaults();
    }

    /** Harbor: tighter bands — medium from $10k; high / callback from $50k. */
    public static RiskPolicy harbor() {
        return new RiskPolicy(
                new BigDecimal("50000"),
                new BigDecimal("10000"),
                LocalTime.of(8, 0),
                LocalTime.of(18, 0),
                40,
                60,
                50,
                25,
                15,
                50,
                25);
    }
}
