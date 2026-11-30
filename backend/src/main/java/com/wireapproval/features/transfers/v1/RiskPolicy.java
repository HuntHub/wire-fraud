package com.wireapproval.features.transfers.v1;

import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * Version-owned risk policy thresholds. Clone with the slice when changing scoring.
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
                new BigDecimal("25000"),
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
