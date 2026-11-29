package com.wireapproval.features.transfers.v1;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.wireapproval.shared.crypto.HashChainService;
import com.wireapproval.shared.domain.AuditEvent;
import com.wireapproval.shared.domain.Gate;
import com.wireapproval.shared.domain.Transfer;
import com.wireapproval.shared.domain.TransferGraph;
import com.wireapproval.shared.domain.VendorProfile;

import java.math.BigDecimal;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransferResponse(
        String transferId,
        String vendorId,
        String vendorName,
        BigDecimal amount,
        String currency,
        String routingNumber,
        String accountNumberMasked,
        String submittedBy,
        String status,
        int riskScore,
        List<String> riskFlags,
        String approvalTier,
        boolean requiresCallback,
        String createdAt,
        String updatedAt,
        String verifiedCallbackPhone,
        String callbackContactName,
        List<GateResponse> gates,
        List<EventResponse> events,
        Boolean hashChainValid
) {
    public static TransferResponse from(TransferGraph graph, VendorProfile vendor, boolean includeAudit) {
        Transfer transfer = graph.transfer();
        List<GateResponse> gates = graph.gates().stream().map(GateResponse::from).toList();
        List<EventResponse> events = includeAudit
                ? graph.events().stream().map(EventResponse::from).toList()
                : List.of();
        return new TransferResponse(
                transfer.transferId(),
                transfer.vendorId(),
                transfer.vendorName(),
                transfer.amount(),
                transfer.currency(),
                transfer.routingNumber(),
                transfer.accountNumberMasked(),
                transfer.submittedBy(),
                transfer.status().name(),
                transfer.riskScore(),
                transfer.riskFlags(),
                transfer.approvalTier() == null ? null : transfer.approvalTier().name(),
                transfer.requiresCallback(),
                transfer.createdAt(),
                transfer.updatedAt(),
                vendor == null ? null : vendor.verifiedCallbackPhone(),
                vendor == null ? null : vendor.callbackContactName(),
                gates,
                events,
                includeAudit ? HashChainService.verify(graph.events()) : null);
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record GateResponse(
            String gateType,
            String slot,
            String requiredRole,
            String status,
            String resolvedBy,
            String resolvedAt,
            String notes
    ) {
        static GateResponse from(Gate gate) {
            return new GateResponse(
                    gate.gateType().name(),
                    gate.slot(),
                    gate.requiredRole().name(),
                    gate.status().name(),
                    gate.resolvedBy(),
                    gate.resolvedAt(),
                    gate.notes());
        }
    }

    public record EventResponse(
            String eventId,
            String eventType,
            String actorId,
            String actorRole,
            String previousStatus,
            String newStatus,
            String notes,
            String prevEventHash,
            String currentHash,
            String timestamp
    ) {
        static EventResponse from(AuditEvent event) {
            return new EventResponse(
                    event.eventId(),
                    event.eventType().name(),
                    event.actorId(),
                    event.actorRole(),
                    event.previousStatus(),
                    event.newStatus(),
                    event.notes(),
                    event.prevEventHash(),
                    event.currentHash(),
                    event.timestamp());
        }
    }
}
