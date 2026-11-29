package com.wireapproval.api.web;

import java.math.BigDecimal;

public record CreateTransferRequest(
        String vendorId,
        String vendorName,
        BigDecimal amount,
        String currency,
        String routingNumber,
        String accountNumber
) {
}
