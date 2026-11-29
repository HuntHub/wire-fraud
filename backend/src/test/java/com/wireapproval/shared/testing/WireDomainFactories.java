package com.wireapproval.shared.testing;

import com.wireapproval.shared.crypto.AccountFingerprint;
import com.wireapproval.shared.crypto.HashChainService;
import com.wireapproval.shared.crypto.Timestamps;
import com.wireapproval.shared.domain.ApprovalTier;
import com.wireapproval.shared.domain.AuditEvent;
import com.wireapproval.shared.domain.EventType;
import com.wireapproval.shared.domain.Gate;
import com.wireapproval.shared.domain.GateStatus;
import com.wireapproval.shared.domain.GateType;
import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.domain.Transfer;
import com.wireapproval.shared.domain.TransferStatus;
import com.wireapproval.shared.domain.VendorProfile;
import org.instancio.Instancio;
import org.instancio.Select;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class WireDomainFactories {
    private WireDomainFactories() {
    }

    public static VendorProfile buildVendor(String routingNumber, String accountNumber) {
        return Instancio.of(VendorProfile.class)
                .set(Select.field(VendorProfile::verifiedRoutingNumber), routingNumber)
                .set(Select.field(VendorProfile::demoAccountNumber), accountNumber)
                .set(Select.field(VendorProfile::verifiedAccountHash), AccountFingerprint.sha256(accountNumber))
                .create();
    }

    public static Transfer buildTransfer(String submittedBy, BigDecimal amount) {
        return Instancio.of(Transfer.class)
                .set(Select.field(Transfer::submittedBy), submittedBy)
                .set(Select.field(Transfer::amount), amount)
                .set(Select.field(Transfer::currency), "USD")
                .set(Select.field(Transfer::status), TransferStatus.PENDING_APPROVAL)
                .set(Select.field(Transfer::approvalTier), ApprovalTier.DUAL_PARALLEL)
                .create();
    }

    public static Gate buildGate(
            String transferId,
            GateType gateType,
            String slot,
            Role requiredRole,
            GateStatus status,
            String resolvedBy
    ) {
        return Instancio.of(Gate.class)
                .set(Select.field(Gate::transferId), transferId)
                .set(Select.field(Gate::gateType), gateType)
                .set(Select.field(Gate::slot), slot)
                .set(Select.field(Gate::requiredRole), requiredRole)
                .set(Select.field(Gate::status), status)
                .set(Select.field(Gate::resolvedBy), resolvedBy)
                .create();
    }

    public static List<AuditEvent> buildValidChain(String transferId, List<EventSpec> specs) {
        List<AuditEvent> events = new ArrayList<>(specs.size());
        String prevHash = HashChainService.GENESIS;
        Instant base = Instant.parse("2026-11-16T15:00:00Z");
        for (int idx = 0; idx < specs.size(); idx++) {
            EventSpec spec = specs.get(idx);
            String timestamp = Timestamps.format(base.plusSeconds(idx));
            String currentHash = HashChainService.currentHash(
                    prevHash,
                    transferId,
                    spec.eventType().name(),
                    spec.actorId(),
                    spec.newStatus(),
                    timestamp);
            String eventId = "evt-" + idx;
            events.add(new AuditEvent(
                    eventId,
                    transferId,
                    spec.eventType(),
                    spec.actorId(),
                    spec.actorRole().name(),
                    idx == 0 ? "NONE" : specs.get(idx - 1).newStatus(),
                    spec.newStatus(),
                    null,
                    prevHash,
                    currentHash,
                    timestamp,
                    "EVENT#" + timestamp + "#" + eventId));
            prevHash = currentHash;
        }
        return List.copyOf(events);
    }

    public record EventSpec(EventType eventType, String actorId, Role actorRole, String newStatus) {
    }
}
