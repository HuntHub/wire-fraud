package com.wireapproval.features.transfers.v2;

import com.wireapproval.shared.domain.ApprovalTier;
import com.wireapproval.shared.domain.RiskAssessment;
import com.wireapproval.shared.domain.VendorProfile;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public class RiskScoringService {
    public static final ZoneId NEW_YORK = ZoneId.of("America/New_York");
    private final Function<String, RiskPolicy> policyForTenant;

    public RiskScoringService() {
        this(TenantPolicyPacks::forTenant);
    }

    public RiskScoringService(RiskPolicy policy) {
        this(tenantId -> policy);
    }

    public RiskScoringService(Function<String, RiskPolicy> policyForTenant) {
        this.policyForTenant = policyForTenant;
    }

    public RiskAssessment score(
            BigDecimal amount,
            String routingNumber,
            String accountHash,
            Instant submittedAt,
            VendorProfile vendor,
            String tenantId
    ) {
        RiskPolicy policy = policyForTenant.apply(tenantId);
        int score = 0;
        List<String> flags = new ArrayList<>();
        boolean requiresCallback = false;

        if (vendor == null) {
            score += policy.newBeneficiaryPoints();
            flags.add("NEW_BENEFICIARY");
            requiresCallback = true;
        } else if (!vendor.verifiedRoutingNumber().equals(routingNumber)
                || !vendor.verifiedAccountHash().equals(accountHash)) {
            score += policy.bankDetailsChangedPoints();
            flags.add("BANK_DETAILS_CHANGED");
            requiresCallback = true;
        }

        if (amount.compareTo(policy.highValue()) > 0) {
            score += policy.highValuePoints();
            flags.add("HIGH_VALUE");
            requiresCallback = true;
        } else if (amount.compareTo(policy.mediumValue()) >= 0) {
            score += policy.mediumValuePoints();
            flags.add("MEDIUM_VALUE");
        }

        if (isAfterHours(submittedAt, policy)) {
            score += policy.afterHoursPoints();
            flags.add("AFTER_HOURS_SUBMISSION");
        }

        ApprovalTier tier;
        if (score >= policy.dualParallelScoreFloor() || requiresCallback) {
            tier = ApprovalTier.DUAL_PARALLEL;
        } else if (score >= policy.dualSequentialScoreFloor()) {
            tier = ApprovalTier.DUAL_SEQUENTIAL;
        } else {
            tier = ApprovalTier.SINGLE;
        }
        return new RiskAssessment(score, List.copyOf(flags), requiresCallback, tier);
    }

    public boolean isAfterHours(Instant submittedAt) {
        return isAfterHours(submittedAt, TenantPolicyPacks.northstar());
    }

    private boolean isAfterHours(Instant submittedAt, RiskPolicy policy) {
        ZonedDateTime local = submittedAt.atZone(NEW_YORK);
        DayOfWeek day = local.getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            return true;
        }
        LocalTime time = local.toLocalTime();
        return time.isBefore(policy.marketOpen()) || !time.isBefore(policy.marketClose());
    }
}
