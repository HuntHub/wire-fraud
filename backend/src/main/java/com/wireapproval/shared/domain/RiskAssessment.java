package com.wireapproval.shared.domain;

import java.util.List;

public record RiskAssessment(
        int riskScore,
        List<String> riskFlags,
        boolean requiresCallback,
        ApprovalTier approvalTier
) {
}
