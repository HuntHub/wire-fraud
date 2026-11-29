package com.wireapproval.features.vendors.v1;

import com.wireapproval.platform.identity.RequestIdentityResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/vendors")
public class VendorController {
    private final VendorDirectoryService vendors;
    private final RequestIdentityResolver identity;

    public VendorController(VendorDirectoryService vendors, RequestIdentityResolver identity) {
        this.vendors = vendors;
        this.identity = identity;
    }

    @GetMapping
    List<VendorResponse> list(HttpServletRequest request) {
        identity.resolve(request);
        return vendors.listVendors().stream().map(VendorResponse::from).toList();
    }

    @PostMapping("/seed")
    List<VendorResponse> seed(HttpServletRequest request) {
        identity.resolve(request);
        vendors.seedVendors();
        return vendors.listVendors().stream().map(VendorResponse::from).toList();
    }
}
