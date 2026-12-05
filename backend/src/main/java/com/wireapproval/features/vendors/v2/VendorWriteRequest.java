package com.wireapproval.features.vendors.v2;

public record VendorWriteRequest(
        String vendorId,
        String legalName,
        String verifiedRoutingNumber,
        String accountNumber,
        String verifiedCallbackPhone,
        String callbackContactName
) {
}
