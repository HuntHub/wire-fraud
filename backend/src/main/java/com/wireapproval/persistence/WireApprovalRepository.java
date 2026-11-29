package com.wireapproval.persistence;

import com.wireapproval.domain.AuditEvent;
import com.wireapproval.domain.Gate;
import com.wireapproval.domain.RiskAssessment;
import com.wireapproval.domain.Transfer;
import com.wireapproval.domain.TransferGraph;
import com.wireapproval.domain.TransferStatus;
import com.wireapproval.domain.VendorProfile;

import java.util.List;
import java.util.Optional;

public interface WireApprovalRepository {
    Optional<String> findTransferIdByIdempotencyKey(String clientKey);

    void createTransfer(Transfer transfer, AuditEvent firstEvent, String idempotencyKey, long ttlEpochSeconds);

    Optional<Transfer> findTransfer(String transferId);

    TransferGraph loadGraph(String transferId);

    List<Transfer> listTransfers();

    Optional<VendorProfile> findVendor(String vendorId);

    void putVendor(VendorProfile vendor);

    void updateExecutionArn(Transfer transfer, String executionArn, String updatedAt);

    void transactScore(Transfer current, RiskAssessment assessment, AuditEvent event);

    void transactOpenGate(Transfer current, TransferStatus status, AuditEvent event, Gate gate);

    void putGateIfAbsent(Gate gate);

    void transactDecision(Transfer current, Gate gate, AuditEvent event);

    void transactTerminal(Transfer current, TransferStatus status, AuditEvent event, List<Gate> gateUpdates);
}
