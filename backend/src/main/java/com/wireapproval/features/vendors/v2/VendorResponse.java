package com.wireapproval.features.vendors.v2;

import com.wireapproval.shared.domain.VendorProfile;

public record VendorResponse(
        String vendorId,
        String legalName,
        String verifiedRoutingNumber,
        String demoAccountNumber,
        String verifiedCallbackPhone,
        String callbackContactName,
        String lastVerifiedAt,
        boolean active
) {
    public static VendorResponse from(VendorProfile vendor) {
        return new VendorResponse(
                vendor.vendorId(),
                vendor.legalName(),
                vendor.verifiedRoutingNumber(),
                vendor.demoAccountNumber(),
                vendor.verifiedCallbackPhone(),
                vendor.callbackContactName(),
                vendor.lastVerifiedAt(),
                vendor.active());
    }
}
