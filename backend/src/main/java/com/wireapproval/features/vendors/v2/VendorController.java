package com.wireapproval.features.vendors.v2;

import com.wireapproval.platform.identity.RequestIdentityResolver;
import com.wireapproval.shared.domain.ActorContext;
import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.error.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v2/vendors")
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

    @PostMapping
    VendorResponse create(@RequestBody VendorWriteRequest body, HttpServletRequest request) {
        requireWriter(request);
        return VendorResponse.from(vendors.createVendor(body));
    }

    @PutMapping("/{vendorId}")
    VendorResponse update(
            @PathVariable String vendorId,
            @RequestBody VendorWriteRequest body,
            HttpServletRequest request
    ) {
        requireWriter(request);
        return VendorResponse.from(vendors.updateVendor(vendorId, body));
    }

    @DeleteMapping("/{vendorId}")
    VendorResponse deactivate(@PathVariable String vendorId, HttpServletRequest request) {
        requireWriter(request);
        return VendorResponse.from(vendors.deactivateVendor(vendorId));
    }

    @PostMapping("/seed")
    List<VendorResponse> seed(HttpServletRequest request) {
        identity.resolve(request);
        vendors.seedVendors();
        return vendors.listVendors().stream().map(VendorResponse::from).toList();
    }

    private ActorContext requireWriter(HttpServletRequest request) {
        ActorContext actor = identity.resolve(request);
        if (actor.role() != Role.FINANCE_MANAGER && actor.role() != Role.CONTROLLER) {
            throw new UnauthorizedException("FINANCE_MANAGER or CONTROLLER role required.");
        }
        return actor;
    }
}
