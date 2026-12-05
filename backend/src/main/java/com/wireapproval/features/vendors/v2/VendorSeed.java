package com.wireapproval.features.vendors.v2;

import com.wireapproval.shared.crypto.AccountFingerprint;
import com.wireapproval.shared.domain.VendorProfile;

import java.util.List;
import java.util.Map;

public final class VendorSeed {
    public static final String VERIFIED_AT = "2026-01-15T15:00:00.000Z";

    private static final VendorProfile ACME = vendor(
            "acme-capital", "Acme Capital LP", "021000021", "1002003001", "+1-212-555-0140", "Jordan Hale");
    private static final VendorProfile NORTHSTAR_FUND = vendor(
            "northstar-fund", "Northstar Fund Admin", "026009593", "2003004002", "+1-312-555-0177", "Priya Shah");
    private static final VendorProfile SUMMIT = vendor(
            "summit-legal", "Summit Legal Partners", "121000358", "3004005003", "+1-415-555-0190", "Elena Vasquez");
    private static final VendorProfile HARBOR_CUSTODY = vendor(
            "harbor-custody", "Harbor Custody LLC", "021000021", "4005006004", "+1-646-555-0122", "Maya Chen");

    private static final Map<String, List<VendorProfile>> BY_TENANT = Map.of(
            "northstar", List.of(ACME, NORTHSTAR_FUND, SUMMIT),
            "harbor", List.of(HARBOR_CUSTODY));

    private VendorSeed() {
    }

    public static List<VendorProfile> forTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            return List.of();
        }
        return BY_TENANT.getOrDefault(tenantId, List.of());
    }

    public static List<VendorProfile> all() {
        return List.of(ACME, NORTHSTAR_FUND, SUMMIT, HARBOR_CUSTODY);
    }

    private static VendorProfile vendor(
            String id,
            String legalName,
            String routing,
            String account,
            String phone,
            String contact
    ) {
        return new VendorProfile(
                id,
                legalName,
                routing,
                AccountFingerprint.sha256(account),
                account,
                phone,
                contact,
                VERIFIED_AT,
                true);
    }
}
