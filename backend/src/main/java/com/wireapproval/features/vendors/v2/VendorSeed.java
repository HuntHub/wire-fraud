package com.wireapproval.features.vendors.v2;

import com.wireapproval.shared.crypto.AccountFingerprint;
import com.wireapproval.shared.domain.VendorProfile;

import java.util.List;

public final class VendorSeed {
    public static final String VERIFIED_AT = "2026-01-15T15:00:00.000Z";

    private VendorSeed() {
    }

    public static List<VendorProfile> all() {
        return List.of(
                vendor("acme-capital", "Acme Capital LP", "021000021", "1002003001", "+1-212-555-0140", "Jordan Hale"),
                vendor("northstar-fund", "Northstar Fund Admin", "026009593", "2003004002", "+1-312-555-0177", "Priya Shah"),
                vendor("summit-legal", "Summit Legal Partners", "121000358", "3004005003", "+1-415-555-0190", "Elena Vasquez"),
                vendor("harbor-custody", "Harbor Custody LLC", "021000021", "4005006004", "+1-646-555-0122", "Maya Chen")
        );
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
                VERIFIED_AT);
    }
}
