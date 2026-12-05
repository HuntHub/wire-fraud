package com.wireapproval.features.transfers.v2;

import com.wireapproval.shared.crypto.AccountFingerprint;
import com.wireapproval.shared.domain.ApprovalTier;
import com.wireapproval.shared.domain.RiskAssessment;
import com.wireapproval.shared.domain.VendorProfile;
import com.wireapproval.shared.testing.WireDomainFactories;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiskScoringServiceTest {
    private final RiskScoringService scoring = new RiskScoringService();
    private final Instant businessHours = Instant.parse("2026-11-16T15:00:00Z");
    private final Instant saturday = Instant.parse("2026-11-14T15:00:00Z");

    @Test
    void newBeneficiaryRequiresCallbackAndParallelApproval() {
        RiskAssessment result = scoring.score(new BigDecimal("1000.00"), "021000021", hash("1002003001"), businessHours, null, "northstar");

        assertEquals(40, result.riskScore());
        assertEquals(ApprovalTier.DUAL_PARALLEL, result.approvalTier());
        assertTrue(result.requiresCallback());
        assertEquals(List.of("NEW_BENEFICIARY"), result.riskFlags());
    }

    @Test
    void changedAccountHashOutranksAKnownVendor() {
        RiskAssessment result = scoring.score(
                new BigDecimal("1000.00"),
                "021000021",
                hash("9999888877"),
                businessHours,
                acme(),
                "northstar");

        assertEquals(60, result.riskScore());
        assertTrue(result.requiresCallback());
        assertEquals(ApprovalTier.DUAL_PARALLEL, result.approvalTier());
        assertTrue(result.riskFlags().contains("BANK_DETAILS_CHANGED"));
    }

    @Test
    void changedRoutingNumberIsABankDetailChange() {
        RiskAssessment result = scoring.score(
                new BigDecimal("1000.00"),
                "111000025",
                hash("1002003001"),
                businessHours,
                acme(),
                "northstar");

        assertTrue(result.riskFlags().contains("BANK_DETAILS_CHANGED"));
        assertTrue(result.requiresCallback());
    }

    @Test
    void amountAboveOneHundredThousandRequiresCallback() {
        RiskAssessment result = scoring.score(
                new BigDecimal("100000.01"),
                "021000021",
                hash("1002003001"),
                businessHours,
                acme(),
                "northstar");

        assertEquals(50, result.riskScore());
        assertTrue(result.riskFlags().contains("HIGH_VALUE"));
        assertTrue(result.requiresCallback());
        assertEquals(ApprovalTier.DUAL_PARALLEL, result.approvalTier());
    }

    @Test
    void amountAtTheBoundariesUsesTheMediumBand() {
        RiskAssessment atFloor = scoreAmount("20000.00");
        RiskAssessment atCeiling = scoreAmount("100000.00");
        RiskAssessment below = scoreAmount("19999.99");

        assertEquals(25, atFloor.riskScore());
        assertEquals(ApprovalTier.DUAL_SEQUENTIAL, atFloor.approvalTier());
        assertFalse(atFloor.requiresCallback());
        assertTrue(atFloor.riskFlags().contains("MEDIUM_VALUE"));

        assertEquals(25, atCeiling.riskScore());
        assertFalse(atCeiling.riskFlags().contains("HIGH_VALUE"));

        assertEquals(0, below.riskScore());
        assertEquals(ApprovalTier.SINGLE, below.approvalTier());
    }

    @Test
    void weekendSubmissionAddsFifteenPoints() {
        RiskAssessment result = scoring.score(
                new BigDecimal("10000.00"),
                "021000021",
                hash("1002003001"),
                saturday,
                acme(),
                "northstar");

        assertEquals(15, result.riskScore());
        assertTrue(result.riskFlags().contains("AFTER_HOURS_SUBMISSION"));
        assertFalse(result.requiresCallback());
        assertEquals(ApprovalTier.SINGLE, result.approvalTier());
    }

    @Test
    void afterHoursEdgesFollowNewYorkBusinessHours() {
        assertFalse(scoring.isAfterHours(Instant.parse("2026-11-16T13:00:00Z")));
        assertTrue(scoring.isAfterHours(Instant.parse("2026-11-16T12:59:00Z")));
        assertFalse(scoring.isAfterHours(Instant.parse("2026-11-16T22:59:00Z")));
        assertTrue(scoring.isAfterHours(Instant.parse("2026-11-16T23:00:00Z")));
        assertTrue(scoring.isAfterHours(saturday));
    }

    private RiskAssessment scoreAmount(String amount) {
        return scoring.score(new BigDecimal(amount), "021000021", hash("1002003001"), businessHours, acme(), "northstar");
    }

    private static VendorProfile acme() {
        return WireDomainFactories.buildVendor("021000021", "1002003001");
    }

    private static String hash(String accountNumber) {
        return AccountFingerprint.sha256(accountNumber);
    }
}
