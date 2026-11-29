package com.wireapproval.shared.domain;

import java.math.BigDecimal;
import java.util.List;

public record Transfer(
        String transferId,
        String vendorId,
        String vendorName,
        BigDecimal amount,
        String currency,
        String routingNumber,
        String accountNumberMasked,
        String accountHash,
        String submittedBy,
        TransferStatus status,
        int riskScore,
        List<String> riskFlags,
        ApprovalTier approvalTier,
        boolean requiresCallback,
        String executionArn,
        String latestEventHash,
        long version,
        String createdAt,
        String updatedAt
) {
}
