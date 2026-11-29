package com.wireapproval.shared.domain;

public record Gate(
        String transferId,
        GateType gateType,
        String slot,
        String taskToken,
        Role requiredRole,
        GateStatus status,
        String resolvedBy,
        String resolvedAt,
        String notes
) {
    public String sortKey() {
        return "GATE#" + gateType.name() + "#" + slot;
    }
}
