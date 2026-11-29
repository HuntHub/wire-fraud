package com.wireapproval.features.transfers.v1;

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

public class RiskScoringService {
    public static final ZoneId NEW_YORK = ZoneId.of("America/New_York");
    private static final BigDecimal HIGH_VALUE = new BigDecimal("100000");
    private static final BigDecimal MEDIUM_VALUE = new BigDecimal("25000");
    private static final LocalTime OPEN = LocalTime.of(8, 0);
    private static final LocalTime CLOSE = LocalTime.of(18, 0);

    public RiskAssessment score(
            BigDecimal amount,
            String routingNumber,
            String accountHash,
            Instant submittedAt,
            VendorProfile vendor
    ) {
        int score = 0;
        List<String> flags = new ArrayList<>();
        boolean requiresCallback = false;

        if (vendor == null) {
            score += 40;
            flags.add("NEW_BENEFICIARY");
            requiresCallback = true;
        } else if (!vendor.verifiedRoutingNumber().equals(routingNumber)
                || !vendor.verifiedAccountHash().equals(accountHash)) {
            score += 60;
            flags.add("BANK_DETAILS_CHANGED");
            requiresCallback = true;
        }

        if (amount.compareTo(HIGH_VALUE) > 0) {
            score += 50;
            flags.add("HIGH_VALUE_OVER_100K");
            requiresCallback = true;
        } else if (amount.compareTo(MEDIUM_VALUE) >= 0) {
            score += 25;
            flags.add("MEDIUM_VALUE_25K_100K");
        }

        if (isAfterHours(submittedAt)) {
            score += 15;
            flags.add("AFTER_HOURS_SUBMISSION");
        }

        ApprovalTier tier;
        if (score >= 50 || requiresCallback) {
            tier = ApprovalTier.DUAL_PARALLEL;
        } else if (score >= 25) {
            tier = ApprovalTier.DUAL_SEQUENTIAL;
        } else {
            tier = ApprovalTier.SINGLE;
        }
        return new RiskAssessment(score, List.copyOf(flags), requiresCallback, tier);
    }

    public static boolean isAfterHours(Instant submittedAt) {
        ZonedDateTime local = submittedAt.atZone(NEW_YORK);
        DayOfWeek day = local.getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            return true;
        }
        LocalTime time = local.toLocalTime();
        return time.isBefore(OPEN) || !time.isBefore(CLOSE);
    }
}
