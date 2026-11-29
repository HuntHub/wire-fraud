package com.wireapproval.api.web;

import com.wireapproval.api.identity.RequestIdentityResolver;
import com.wireapproval.domain.GateType;
import com.wireapproval.domain.TransferGraph;
import com.wireapproval.domain.VendorProfile;
import com.wireapproval.service.CreateTransferCommand;
import com.wireapproval.service.TransferWorkflowService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/transfers")
public class TransferController {
    private final TransferWorkflowService workflow;
    private final RequestIdentityResolver identity;

    public TransferController(TransferWorkflowService workflow, RequestIdentityResolver identity) {
        this.workflow = workflow;
        this.identity = identity;
    }

    @PostMapping
    ResponseEntity<TransferResponse> create(
            HttpServletRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody CreateTransferRequest body
    ) {
        var transfer = workflow.createTransfer(
                identity.resolve(request),
                new CreateTransferCommand(
                        body.vendorId(),
                        body.vendorName(),
                        body.amount(),
                        body.currency(),
                        body.routingNumber(),
                        body.accountNumber()),
                idempotencyKey);
        return ResponseEntity.accepted().body(present(workflow.getTransfer(transfer.transferId()), false));
    }

    @GetMapping
    List<TransferResponse> list(HttpServletRequest request) {
        identity.resolve(request);
        return workflow.listTransfers().stream().map(graph -> present(graph, false)).toList();
    }

    @GetMapping("/{id}")
    TransferResponse get(HttpServletRequest request, @PathVariable("id") String id) {
        identity.resolve(request);
        return present(workflow.getTransfer(id), true);
    }

    @PostMapping("/{id}/gates/{gateType}/{slot}/decision")
    TransferResponse decide(
            HttpServletRequest request,
            @PathVariable("id") String id,
            @PathVariable("gateType") String gateType,
            @PathVariable("slot") String slot,
            @RequestBody DecisionRequest body
    ) {
        if (body == null) {
            throw new IllegalArgumentException("Decision body is required.");
        }
        GateType parsed;
        try {
            parsed = GateType.valueOf(gateType);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unknown gate type " + gateType + ".");
        }
        return present(workflow.decide(identity.resolve(request), id, parsed, slot, body.decision(), body.notes()), true);
    }

    private TransferResponse present(TransferGraph graph, boolean includeAudit) {
        VendorProfile vendor = workflow.findVendor(graph.transfer().vendorId()).orElse(null);
        return TransferResponse.from(graph, vendor, includeAudit);
    }
}
