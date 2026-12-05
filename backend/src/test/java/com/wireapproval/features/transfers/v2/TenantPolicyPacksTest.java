package com.wireapproval.features.transfers.v2;

import com.wireapproval.shared.crypto.AccountFingerprint;
import com.wireapproval.shared.domain.ApprovalTier;
import com.wireapproval.shared.domain.RiskAssessment;
import com.wireapproval.shared.domain.VendorProfile;
import com.wireapproval.shared.testing.WireDomainFactories;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TenantPolicyPacksTest {
    private final RiskScoringService scoring = new RiskScoringService();
    private final Instant midday = Instant.parse("2026-11-16T15:00:00Z");

    @Test
    void harborMediumBandStartsAtTenThousand() {
        RiskAssessment harbor = score("10000.00", "harbor");
        RiskAssessment northstar = score("10000.00", "northstar");

        assertTrue(harbor.riskFlags().contains("MEDIUM_VALUE"));
        assertEquals(ApprovalTier.DUAL_SEQUENTIAL, harbor.approvalTier());
        assertFalse(northstar.riskFlags().contains("MEDIUM_VALUE"));
        assertEquals(ApprovalTier.SINGLE, northstar.approvalTier());
    }

    @Test
    void harborHighBandStartsAtFiftyThousand() {
        RiskAssessment harbor = score("50000.01", "harbor");
        RiskAssessment northstar = score("50000.01", "northstar");

        assertTrue(harbor.riskFlags().contains("HIGH_VALUE"));
        assertTrue(harbor.requiresCallback());
        assertEquals(ApprovalTier.DUAL_PARALLEL, harbor.approvalTier());
        assertTrue(northstar.riskFlags().contains("MEDIUM_VALUE"));
        assertFalse(northstar.requiresCallback());
        assertEquals(ApprovalTier.DUAL_SEQUENTIAL, northstar.approvalTier());
    }

    @Test
    void unknownTenantUsesNorthstarPack() {
        assertEquals(TenantPolicyPacks.northstar(), TenantPolicyPacks.forTenant("acme"));
        assertEquals(TenantPolicyPacks.northstar(), TenantPolicyPacks.forTenant(null));
    }

    private RiskAssessment score(String amount, String tenantId) {
        VendorProfile acme = WireDomainFactories.buildVendor("021000021", "1002003001");
        return scoring.score(
                new BigDecimal(amount),
                "021000021",
                AccountFingerprint.sha256("1002003001"),
                midday,
                acme,
                tenantId);
    }
}
