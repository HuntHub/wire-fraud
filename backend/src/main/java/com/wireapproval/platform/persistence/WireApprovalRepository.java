package com.wireapproval.platform.persistence;

import com.wireapproval.shared.domain.AuditEvent;
import com.wireapproval.shared.domain.Gate;
import com.wireapproval.shared.domain.RiskAssessment;
import com.wireapproval.shared.domain.Transfer;
import com.wireapproval.shared.domain.TransferGraph;
import com.wireapproval.shared.domain.TransferStatus;
import com.wireapproval.shared.domain.VendorProfile;

import java.util.List;
import java.util.Optional;

public interface WireApprovalRepository {
    Optional<String> findTransferIdByIdempotencyKey(String clientKey);

    void createTransfer(Transfer transfer, AuditEvent firstEvent, String idempotencyKey, long ttlEpochSeconds);

    Optional<Transfer> findTransfer(String transferId);

    /** Owning tenant for a transfer; empty when unknown / legacy rows. */
    Optional<String> findTenantId(String transferId);

    TransferGraph loadGraph(String transferId);

    List<Transfer> listTransfers();

    Optional<VendorProfile> findVendor(String vendorId);

    List<VendorProfile> listVendors();

    void putVendor(VendorProfile vendor);

    void updateVendor(VendorProfile vendor);

    void updateExecutionArn(Transfer transfer, String executionArn, String updatedAt);

    void transactScore(Transfer current, RiskAssessment assessment, AuditEvent event);

    void transactOpenGate(Transfer current, TransferStatus status, AuditEvent event, Gate gate);

    void putGateIfAbsent(Gate gate);

    void transactDecision(Transfer current, Gate gate, AuditEvent event);

    void transactTerminal(Transfer current, TransferStatus status, AuditEvent event, List<Gate> gateUpdates);
}
