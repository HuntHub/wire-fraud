package com.wireapproval.features.vendors.v2;

import com.wireapproval.platform.identity.TenantScope;
import com.wireapproval.platform.integrations.VendorDirectoryGateway;
import com.wireapproval.platform.persistence.WireApprovalRepository;
import com.wireapproval.shared.domain.VendorProfile;
import com.wireapproval.shared.error.ConflictException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class VendorDirectoryService implements VendorDirectoryGateway {
    private final WireApprovalRepository repository;

    public VendorDirectoryService(WireApprovalRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<VendorProfile> findVendor(String vendorId) {
        if (vendorId == null || vendorId.isBlank()) {
            return Optional.empty();
        }
        return repository.findVendor(vendorId);
    }

    @Override
    public List<VendorProfile> listVendors() {
        seedVendors();
        return VendorSeed.forTenant(TenantScope.require()).stream()
                .map(seed -> repository.findVendor(seed.vendorId()).orElseThrow(() ->
                        new IllegalStateException("Seeded vendor " + seed.vendorId() + " is missing.")))
                .toList();
    }

    @Override
    public void seedVendors() {
        for (VendorProfile vendor : VendorSeed.forTenant(TenantScope.require())) {
            if (repository.findVendor(vendor.vendorId()).isEmpty()) {
                try {
                    repository.putVendor(vendor);
                } catch (ConflictException ex) {
                    if (repository.findVendor(vendor.vendorId()).isEmpty()) {
                        throw ex;
                    }
                }
            }
        }
    }
}
