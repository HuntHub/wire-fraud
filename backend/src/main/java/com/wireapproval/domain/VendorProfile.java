package com.wireapproval.domain;

public record VendorProfile(
        String vendorId,
        String legalName,
        String verifiedRoutingNumber,
        String verifiedAccountHash,
        String demoAccountNumber,
        String verifiedCallbackPhone,
        String callbackContactName,
        String lastVerifiedAt
) {
}
