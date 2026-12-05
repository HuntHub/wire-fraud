package com.wireapproval.shared.domain;

public record VendorProfile(
        String vendorId,
        String legalName,
        String verifiedRoutingNumber,
        String verifiedAccountHash,
        String demoAccountNumber,
        String verifiedCallbackPhone,
        String callbackContactName,
        String lastVerifiedAt,
        boolean active
) {
}
