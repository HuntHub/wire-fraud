package com.wireapproval.platform.persistence;

import com.wireapproval.platform.identity.TenantScope;
import com.wireapproval.shared.domain.AuditEvent;
import com.wireapproval.shared.domain.Gate;
import com.wireapproval.shared.domain.GateStatus;
import com.wireapproval.shared.domain.RiskAssessment;
import com.wireapproval.shared.domain.Transfer;
import com.wireapproval.shared.domain.TransferGraph;
import com.wireapproval.shared.domain.TransferStatus;
import com.wireapproval.shared.domain.VendorProfile;
import com.wireapproval.shared.error.ConflictException;
import com.wireapproval.shared.error.NotFoundException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryWireApprovalRepository implements WireApprovalRepository {
    private final Map<String, String> idempotencyLocks = new HashMap<>();
    private final Map<String, String> tenantByTransferId = new HashMap<>();
    private final Map<String, Transfer> transfers = new HashMap<>();
    private final Map<String, Map<String, Gate>> gatesByTransfer = new HashMap<>();
    private final Map<String, List<AuditEvent>> eventsByTransfer = new HashMap<>();
    private final Map<String, VendorProfile> vendors = new LinkedHashMap<>();

    @Override
    public synchronized Optional<String> findTransferIdByIdempotencyKey(String clientKey) {
        return Optional.ofNullable(idempotencyLocks.get(TenantIsolation.idempotencyStorageKey(clientKey)));
    }

    @Override
    public synchronized void createTransfer(Transfer transfer, AuditEvent firstEvent, String idempotencyKey, long ttlEpochSeconds) {
        String scopedKey = TenantIsolation.idempotencyStorageKey(idempotencyKey);
        if (idempotencyLocks.containsKey(scopedKey) || transfers.containsKey(transfer.transferId())) {
            throw new ConflictException("The wire changed before this update was saved.");
        }
        String tenantId = TenantScope.require();
        idempotencyLocks.put(scopedKey, transfer.transferId());
        tenantByTransferId.put(transfer.transferId(), tenantId);
        transfers.put(transfer.transferId(), transfer);
        gatesByTransfer.put(transfer.transferId(), new LinkedHashMap<>());
        List<AuditEvent> events = new ArrayList<>();
        events.add(firstEvent);
        eventsByTransfer.put(transfer.transferId(), events);
    }

    @Override
    public synchronized Optional<Transfer> findTransfer(String transferId) {
        Transfer transfer = transfers.get(transferId);
        if (transfer == null) {
            return Optional.empty();
        }
        TenantIsolation.assertTenantReadable(transferId, tenantByTransferId.get(transferId));
        return Optional.of(transfer);
    }

    @Override
    public synchronized Optional<String> findTenantId(String transferId) {
        return Optional.ofNullable(tenantByTransferId.get(transferId));
    }

    @Override
    public synchronized TransferGraph loadGraph(String transferId) {
        Transfer transfer = transfers.get(transferId);
        if (transfer == null) {
            throw new NotFoundException("Wire " + transferId + " was not found.");
        }
        TenantIsolation.assertTenantReadable(transferId, tenantByTransferId.get(transferId));
        List<Gate> gates = gatesByTransfer.getOrDefault(transferId, Map.of()).values().stream()
                .sorted(Comparator.comparing(Gate::sortKey))
                .toList();
        List<AuditEvent> events = eventsByTransfer.getOrDefault(transferId, List.of()).stream()
                .sorted(Comparator.comparing(AuditEvent::sortKey))
                .toList();
        return new TransferGraph(transfer, gates, events);
    }

    @Override
    public synchronized List<Transfer> listTransfers() {
        String tenantId = TenantScope.require();
        return transfers.values().stream()
                .filter(transfer -> tenantId.equals(tenantByTransferId.get(transfer.transferId())))
                .sorted(Comparator.comparing((Transfer t) -> t.createdAt() + "#" + t.transferId()).reversed())
                .toList();
    }

    @Override
    public synchronized Optional<VendorProfile> findVendor(String vendorId) {
        return TenantIsolation.vendorPartitionKeyIfScoped(vendorId)
                .map(vendors::get);
    }

    @Override
    public synchronized List<VendorProfile> listVendors() {
        String prefix = "TENANT#" + TenantScope.require() + "#VENDOR#";
        return vendors.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(prefix))
                .map(Map.Entry::getValue)
                .sorted(Comparator.comparing(VendorProfile::vendorId))
                .toList();
    }

    @Override
    public synchronized void putVendor(VendorProfile vendor) {
        String key = TenantIsolation.vendorPartitionKey(vendor.vendorId());
        if (vendors.containsKey(key)) {
            throw new ConflictException("Vendor " + vendor.vendorId() + " already exists.");
        }
        vendors.put(key, vendor);
    }

    @Override
    public synchronized void updateVendor(VendorProfile vendor) {
        String key = TenantIsolation.vendorPartitionKey(vendor.vendorId());
        if (!vendors.containsKey(key)) {
            throw new NotFoundException("Vendor " + vendor.vendorId() + " was not found.");
        }
        vendors.put(key, vendor);
    }

    @Override
    public synchronized void updateExecutionArn(Transfer transfer, String executionArn, String updatedAt) {
        Transfer stored = requireVersion(transfer.transferId(), transfer.version());
        if (stored.executionArn() != null && !stored.executionArn().isBlank()) {
            throw new ConflictException("The wire changed before this update was saved.");
        }
        transfers.put(transfer.transferId(), new Transfer(
                stored.transferId(),
                stored.vendorId(),
                stored.vendorName(),
                stored.amount(),
                stored.currency(),
                stored.routingNumber(),
                stored.accountNumberMasked(),
                stored.accountHash(),
                stored.submittedBy(),
                stored.status(),
                stored.riskScore(),
                stored.riskFlags(),
                stored.approvalTier(),
                stored.requiresCallback(),
                executionArn,
                stored.latestEventHash(),
                stored.version() + 1,
                stored.createdAt(),
                updatedAt));
    }

    @Override
    public synchronized void transactScore(Transfer current, RiskAssessment assessment, AuditEvent event) {
        Transfer stored = requireVersion(current.transferId(), current.version());
        if (stored.status() != TransferStatus.INITIATED) {
            throw new ConflictException("The wire changed before this update was saved.");
        }
        transfers.put(current.transferId(), new Transfer(
                stored.transferId(),
                stored.vendorId(),
                stored.vendorName(),
                stored.amount(),
                stored.currency(),
                stored.routingNumber(),
                stored.accountNumberMasked(),
                stored.accountHash(),
                stored.submittedBy(),
                TransferStatus.SCREENING,
                assessment.riskScore(),
                List.copyOf(assessment.riskFlags()),
                assessment.approvalTier(),
                assessment.requiresCallback(),
                stored.executionArn(),
                event.currentHash(),
                stored.version() + 1,
                stored.createdAt(),
                event.timestamp()));
        appendEvent(current.transferId(), event);
    }

    @Override
    public synchronized void transactOpenGate(Transfer current, TransferStatus status, AuditEvent event, Gate gate) {
        Transfer stored = requireVersion(current.transferId(), current.version());
        if (stored.status() != current.status()) {
            throw new ConflictException("The wire changed before this update was saved.");
        }
        Map<String, Gate> gates = gatesByTransfer.computeIfAbsent(current.transferId(), ignored -> new LinkedHashMap<>());
        if (gates.containsKey(gate.sortKey())) {
            throw new ConflictException("The wire changed before this update was saved.");
        }
        transfers.put(current.transferId(), withStatusAndEvent(stored, status, event));
        gates.put(gate.sortKey(), gate);
        appendEvent(current.transferId(), event);
    }

    @Override
    public synchronized void putGateIfAbsent(Gate gate) {
        Map<String, Gate> gates = gatesByTransfer.computeIfAbsent(gate.transferId(), ignored -> new LinkedHashMap<>());
        Gate existing = gates.get(gate.sortKey());
        if (existing == null) {
            gates.put(gate.sortKey(), gate);
            return;
        }
        if (existing.status() != GateStatus.PENDING) {
            throw new ConflictException("Gate " + gate.sortKey() + " is already " + existing.status() + ".");
        }
        if (!gate.taskToken().equals(existing.taskToken())) {
            throw new IllegalStateException("Gate " + gate.sortKey() + " is already waiting on a different task token.");
        }
    }

    @Override
    public synchronized void transactDecision(Transfer current, Gate gate, AuditEvent event) {
        Transfer stored = requireVersion(current.transferId(), current.version());
        Map<String, Gate> gates = gatesByTransfer.getOrDefault(current.transferId(), Map.of());
        Gate existing = gates.get(gate.sortKey());
        if (existing == null || existing.status() != GateStatus.PENDING) {
            throw new ConflictException("The wire changed before this update was saved.");
        }
        transfers.put(current.transferId(), withStatusAndEvent(stored, stored.status(), event));
        gates.put(gate.sortKey(), gate);
        appendEvent(current.transferId(), event);
    }

    @Override
    public synchronized void transactTerminal(Transfer current, TransferStatus status, AuditEvent event, List<Gate> gateUpdates) {
        Transfer stored = requireVersion(current.transferId(), current.version());
        Map<String, Gate> gates = gatesByTransfer.computeIfAbsent(current.transferId(), ignored -> new LinkedHashMap<>());
        for (Gate update : gateUpdates) {
            Gate existing = gates.get(update.sortKey());
            if (existing == null || existing.status() != GateStatus.PENDING) {
                throw new ConflictException("The wire changed before this update was saved.");
            }
        }
        transfers.put(current.transferId(), withStatusAndEvent(stored, status, event));
        for (Gate update : gateUpdates) {
            gates.put(update.sortKey(), update);
        }
        appendEvent(current.transferId(), event);
    }

    private Transfer requireVersion(String transferId, long expectedVersion) {
        Transfer stored = transfers.get(transferId);
        if (stored == null || stored.version() != expectedVersion) {
            throw new ConflictException("The wire changed before this update was saved.");
        }
        return stored;
    }

    private void appendEvent(String transferId, AuditEvent event) {
        List<AuditEvent> events = eventsByTransfer.computeIfAbsent(transferId, ignored -> new ArrayList<>());
        boolean duplicateSortKey = events.stream().anyMatch(existing -> existing.sortKey().equals(event.sortKey()));
        if (duplicateSortKey) {
            throw new ConflictException("The wire changed before this update was saved.");
        }
        events.add(event);
    }

    private static Transfer withStatusAndEvent(Transfer stored, TransferStatus status, AuditEvent event) {
        return new Transfer(
                stored.transferId(),
                stored.vendorId(),
                stored.vendorName(),
                stored.amount(),
                stored.currency(),
                stored.routingNumber(),
                stored.accountNumberMasked(),
                stored.accountHash(),
                stored.submittedBy(),
                status,
                stored.riskScore(),
                stored.riskFlags(),
                stored.approvalTier(),
                stored.requiresCallback(),
                stored.executionArn(),
                event.currentHash(),
                stored.version() + 1,
                stored.createdAt(),
                event.timestamp());
    }
}
