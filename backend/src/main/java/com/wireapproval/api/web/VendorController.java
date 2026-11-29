package com.wireapproval.api.web;

import com.wireapproval.api.identity.RequestIdentityResolver;
import com.wireapproval.service.TransferWorkflowService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/vendors")
public class VendorController {
    private final TransferWorkflowService workflow;
    private final RequestIdentityResolver identity;

    public VendorController(TransferWorkflowService workflow, RequestIdentityResolver identity) {
        this.workflow = workflow;
        this.identity = identity;
    }

    @GetMapping
    List<VendorResponse> list(HttpServletRequest request) {
        identity.resolve(request);
        return workflow.listVendors().stream().map(VendorResponse::from).toList();
    }

    @PostMapping("/seed")
    List<VendorResponse> seed(HttpServletRequest request) {
        identity.resolve(request);
        workflow.seedVendors();
        return workflow.listVendors().stream().map(VendorResponse::from).toList();
    }
}
