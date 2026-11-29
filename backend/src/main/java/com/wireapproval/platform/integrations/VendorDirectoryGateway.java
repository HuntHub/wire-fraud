package com.wireapproval.platform.integrations;

import com.wireapproval.shared.domain.VendorProfile;

import java.util.List;
import java.util.Optional;

public interface VendorDirectoryGateway {
    Optional<VendorProfile> findVendor(String vendorId);

    List<VendorProfile> listVendors();

    void seedVendors();
}
