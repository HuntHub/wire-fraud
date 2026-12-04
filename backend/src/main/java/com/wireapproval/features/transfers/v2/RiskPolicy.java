package com.wireapproval.features.transfers.v2;

import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * v2 policy: medium tier starts at $20k; callback/approval waits match v1 (24h) in ASL.
 */
public record RiskPolicy(
        BigDecimal highValue,
        BigDecimal mediumValue,
        LocalTime marketOpen,
        LocalTime marketClose,
        int newBeneficiaryPoints,
        int bankDetailsChangedPoints,
        int highValuePoints,
        int mediumValuePoints,
        int afterHoursPoints,
        int dualParallelScoreFloor,
        int dualSequentialScoreFloor
) {
    public static RiskPolicy defaults() {
        return new RiskPolicy(
                new BigDecimal("100000"),
                new BigDecimal("20000"),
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
