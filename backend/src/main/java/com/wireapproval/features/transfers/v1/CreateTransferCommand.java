package com.wireapproval.features.transfers.v1;

import java.math.BigDecimal;

public record CreateTransferCommand(
        String vendorId,
        String vendorName,
        BigDecimal amount,
        String currency,
        String routingNumber,
        String accountNumber
) {
}
