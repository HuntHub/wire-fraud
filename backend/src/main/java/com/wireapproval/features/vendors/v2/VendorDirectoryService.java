package com.wireapproval.features.vendors.v2;

import com.wireapproval.platform.identity.TenantScope;
import com.wireapproval.platform.integrations.VendorDirectoryGateway;
import com.wireapproval.platform.persistence.WireApprovalRepository;
import com.wireapproval.shared.crypto.AccountFingerprint;
import com.wireapproval.shared.crypto.Timestamps;
import com.wireapproval.shared.domain.VendorProfile;
import com.wireapproval.shared.error.ConflictException;
import com.wireapproval.shared.error.NotFoundException;
import org.springframework.stereotype.Service;

import java.time.Instant;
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
        return repository.listVendors().stream().filter(VendorProfile::active).toList();
    }

    public VendorProfile createVendor(VendorWriteRequest request) {
        TenantScope.require();
        VendorProfile vendor = toProfile(requireVendorId(request.vendorId()), request, true);
        repository.putVendor(vendor);
        return vendor;
    }

    public VendorProfile updateVendor(String vendorId, VendorWriteRequest request) {
        TenantScope.require();
        String id = requireVendorId(vendorId);
        VendorProfile existing = repository.findVendor(id)
                .orElseThrow(() -> new NotFoundException("Vendor " + id + " was not found."));
        VendorProfile vendor = toProfile(id, request, existing.active());
        repository.updateVendor(vendor);
        return vendor;
    }

    public VendorProfile deactivateVendor(String vendorId) {
        TenantScope.require();
        String id = requireVendorId(vendorId);
        VendorProfile existing = repository.findVendor(id)
                .orElseThrow(() -> new NotFoundException("Vendor " + id + " was not found."));
        if (!existing.active()) {
            return existing;
        }
        VendorProfile deactivated = new VendorProfile(
                existing.vendorId(),
                existing.legalName(),
                existing.verifiedRoutingNumber(),
                existing.verifiedAccountHash(),
                existing.demoAccountNumber(),
                existing.verifiedCallbackPhone(),
                existing.callbackContactName(),
                existing.lastVerifiedAt(),
                false);
        repository.updateVendor(deactivated);
        return deactivated;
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

    private static VendorProfile toProfile(String vendorId, VendorWriteRequest request, boolean active) {
        String legalName = requireText(request.legalName(), "legalName");
        String routing = requireText(request.verifiedRoutingNumber(), "verifiedRoutingNumber");
        String account = requireText(request.accountNumber(), "accountNumber");
        String phone = requireText(request.verifiedCallbackPhone(), "verifiedCallbackPhone");
        String contact = requireText(request.callbackContactName(), "callbackContactName");
        return new VendorProfile(
                vendorId,
                legalName,
                routing,
                AccountFingerprint.sha256(account),
                account,
                phone,
                contact,
                Timestamps.format(Instant.now()),
                active);
    }

    private static String requireVendorId(String vendorId) {
        String id = requireText(vendorId, "vendorId");
        if (!id.matches("[a-z0-9][a-z0-9-]{1,62}")) {
            throw new IllegalArgumentException("vendorId must be a lowercase slug.");
        }
        return id;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required.");
        }
        return value.trim();
    }
}
