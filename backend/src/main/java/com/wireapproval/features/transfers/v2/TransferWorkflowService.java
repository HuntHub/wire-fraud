package com.wireapproval.features.transfers.v2;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wireapproval.platform.identity.TenantScope;
import com.wireapproval.platform.integrations.StepFunctionsGateway;
import com.wireapproval.platform.integrations.VendorDirectoryGateway;
import com.wireapproval.platform.persistence.WireApprovalRepository;
import com.wireapproval.shared.crypto.AccountFingerprint;
import com.wireapproval.shared.crypto.HashChainService;
import com.wireapproval.shared.crypto.Timestamps;
import com.wireapproval.shared.domain.ActorContext;
import com.wireapproval.shared.domain.AuditEvent;
import com.wireapproval.shared.domain.EventType;
import com.wireapproval.shared.domain.Gate;
import com.wireapproval.shared.domain.GateStatus;
import com.wireapproval.shared.domain.GateType;
import com.wireapproval.shared.domain.RiskAssessment;
import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.domain.Transfer;
import com.wireapproval.shared.domain.TransferGraph;
import com.wireapproval.shared.domain.TransferStatus;
import com.wireapproval.shared.domain.VendorProfile;
import com.wireapproval.shared.error.ConflictException;
import com.wireapproval.shared.error.NotFoundException;
import com.wireapproval.shared.error.SodViolationException;
import com.wireapproval.shared.error.TransactionConflictException;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class TransferWorkflowService {
    private final WireApprovalRepository repository;
    private final VendorDirectoryGateway vendorDirectory;
    private final StepFunctionsGateway stepFunctions;
    private final RiskScoringService riskScoring;
    private final Clock clock;
    private final ObjectMapper objectMapper;

    public TransferWorkflowService(
            WireApprovalRepository repository,
            VendorDirectoryGateway vendorDirectory,
            StepFunctionsGateway stepFunctions,
            RiskScoringService riskScoring,
            Clock clock,
            ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.vendorDirectory = vendorDirectory;
        this.stepFunctions = stepFunctions;
        this.riskScoring = riskScoring;
        this.clock = clock;
        this.objectMapper = objectMapper;
    }

    public Optional<VendorProfile> findVendor(String vendorId) {
        return vendorDirectory.findVendor(vendorId);
    }

    public Transfer createTransfer(ActorContext actor, CreateTransferCommand command, String idempotencyKey) {
        if (actor.role() != Role.SUBMITTER) {
            throw new SodViolationException("Only a submitter can create a wire.");
        }
        validateKey(idempotencyKey);
        validate(command);
        Optional<String> existingId = repository.findTransferIdByIdempotencyKey(idempotencyKey);
        if (existingId.isPresent()) {
            return ensureExecution(repository.loadGraph(existingId.get()).transfer());
        }

        String now = Timestamps.format(clock.instant());
        String transferId = UUID.randomUUID().toString();
        String accountHash = AccountFingerprint.sha256(command.accountNumber());
        AuditEvent submitted = newEvent(
                transferId,
                HashChainService.GENESIS,
                EventType.WIRE_SUBMITTED,
                actor,
                "NONE",
                TransferStatus.INITIATED.name(),
                "Wire submitted.",
                now);
        Transfer transfer = new Transfer(
                transferId,
                blankToNull(command.vendorId()),
                command.vendorName().trim(),
                command.amount(),
                command.currency().trim().toUpperCase(),
                command.routingNumber().trim(),
                AccountFingerprint.mask(command.accountNumber()),
                accountHash,
                actor.userId(),
                TransferStatus.INITIATED,
                0,
                List.of(),
                null,
                false,
                null,
                submitted.currentHash(),
                1,
                now,
                now);
        long ttl = clock.instant().getEpochSecond() + 86_400;
        try {
            repository.createTransfer(transfer, submitted, idempotencyKey, ttl);
        } catch (ConflictException ex) {
            Optional<String> raced = repository.findTransferIdByIdempotencyKey(idempotencyKey);
            if (raced.isEmpty()) {
                throw ex;
            }
            return ensureExecution(repository.loadGraph(raced.get()).transfer());
        }
        return ensureExecution(transfer);
    }

    public List<TransferGraph> listTransfers() {
        List<TransferGraph> graphs = new ArrayList<>();
        for (Transfer transfer : repository.listTransfers()) {
            graphs.add(repository.loadGraph(transfer.transferId()));
        }
        return List.copyOf(graphs);
    }

    public TransferGraph getTransfer(String transferId) {
        return repository.loadGraph(transferId);
    }

    public TransferGraph decide(ActorContext actor, String transferId, GateType gateType, String slot, String decision, String notes) {
        if (notes != null && notes.length() > 2_000) {
            throw new IllegalArgumentException("Notes must be 2000 characters or fewer.");
        }
        String normalized = decision == null ? "" : decision.trim().toUpperCase();
        if (!normalized.equals("APPROVE") && !normalized.equals("REJECT")) {
            throw new IllegalArgumentException("Decision must be APPROVE or REJECT.");
        }
        TransferGraph graph = repository.loadGraph(transferId);
        Gate gate = graph.gates().stream()
                .filter(candidate -> candidate.gateType() == gateType && candidate.slot().equals(slot))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Gate " + gateType + " " + slot + " was not found."));
        if (gate.status() != GateStatus.PENDING) {
            throw new ConflictException("Gate " + gate.sortKey() + " is already " + gate.status() + ".");
        }
        if (gate.taskToken() == null || gate.taskToken().isBlank()) {
            throw new IllegalStateException("Gate " + gate.sortKey() + " has no task token.");
        }
        SegregationOfDuties.check(actor, graph.transfer(), gate, graph.gates());
        String cleanNotes = notes == null ? "" : notes.trim();
        if (normalized.equals("REJECT")) {
            stepFunctions.sendFailure(gate.taskToken(), "REJECTED_BY_APPROVER", rejectionCause(actor, gate, cleanNotes));
            return repository.loadGraph(transferId);
        }

        String now = Timestamps.format(clock.instant());
        EventType eventType = gateType == GateType.CALLBACK ? EventType.CALLBACK_VERIFIED : EventType.GATE_APPROVED;
        AuditEvent event = newEvent(
                transferId,
                graph.transfer().latestEventHash(),
                eventType,
                actor,
                graph.transfer().status().name(),
                graph.transfer().status().name(),
                cleanNotes,
                now);
        Gate resolved = new Gate(
                gate.transferId(),
                gate.gateType(),
                gate.slot(),
                gate.taskToken(),
                gate.requiredRole(),
                GateStatus.APPROVED,
                actor.userId(),
                now,
                cleanNotes);
        repository.transactDecision(graph.transfer(), resolved, event);
        Transfer updated = repository.loadGraph(transferId).transfer();
        stepFunctions.sendSuccess(gate.taskToken(), workflowOutput(updated));
        return repository.loadGraph(transferId);
    }

    public Map<String, Object> scoreAndScreen(String transferId) {
        Transfer transfer = repository.loadGraph(transferId).transfer();
        if (transfer.status() != TransferStatus.INITIATED) {
            throw new IllegalStateException("Expected INITIATED before scoring but found " + transfer.status() + ".");
        }
        String tenantId = repository.findTenantId(transferId).orElse(null);
        VendorProfile vendor = null;
        if (tenantId != null && !tenantId.isBlank()) {
            TenantScope.set(tenantId);
            try {
                vendor = vendorDirectory.findVendor(transfer.vendorId()).orElse(null);
            } finally {
                TenantScope.clear();
            }
        }
        RiskAssessment assessment = riskScoring.score(
                transfer.amount(),
                transfer.routingNumber(),
                transfer.accountHash(),
                Timestamps.parse(transfer.createdAt()),
                vendor,
                tenantId);
        String notes = "Score " + assessment.riskScore()
                + ". Flags: " + (assessment.riskFlags().isEmpty() ? "none" : String.join(", ", assessment.riskFlags()))
                + ". Tier " + assessment.approvalTier().name() + ".";
        AuditEvent event = newEvent(
                transferId,
                transfer.latestEventHash(),
                EventType.RISK_SCORED,
                ActorContext.SYSTEM,
                transfer.status().name(),
                TransferStatus.SCREENING.name(),
                notes,
                Timestamps.format(clock.instant()));
        repository.transactScore(transfer, assessment, event);
        return workflowOutput(transfer.transferId(), assessment);
    }

    public void openGate(String transferId, GateType gateType, String slot, Role requiredRole, String taskToken) {
        if (taskToken == null || taskToken.isBlank()) {
            throw new IllegalArgumentException("Task token is required to open a gate.");
        }
        Transfer transfer = repository.loadGraph(transferId).transfer();
        TransferStatus target = gateType == GateType.CALLBACK
                ? TransferStatus.PENDING_CALLBACK
                : TransferStatus.PENDING_APPROVAL;
        assertGateCanOpen(transfer, gateType, target);
        Gate gate = new Gate(transferId, gateType, slot, taskToken, requiredRole, GateStatus.PENDING, null, null, null);
        if (transfer.status() == target) {
            repository.putGateIfAbsent(gate);
            return;
        }
        String notes = gateType == GateType.CALLBACK
                ? "Callback gate opened for " + requiredRole.name() + "."
                : "Approval gate " + slot + " opened for " + requiredRole.name() + ".";
        EventType eventType = gateType == GateType.CALLBACK ? EventType.CALLBACK_REQUESTED : EventType.APPROVAL_REQUESTED;
        AuditEvent event = newEvent(
                transferId,
                transfer.latestEventHash(),
                eventType,
                ActorContext.SYSTEM,
                transfer.status().name(),
                target.name(),
                notes,
                Timestamps.format(clock.instant()));
        try {
            repository.transactOpenGate(transfer, target, event, gate);
        } catch (TransactionConflictException ex) {
            Transfer fresh = repository.loadGraph(transferId).transfer();
            if (fresh.status() != target) {
                throw ex;
            }
            repository.putGateIfAbsent(gate);
        }
    }

    public void finalizeRelease(String transferId) {
        TransferGraph graph = repository.loadGraph(transferId);
        Transfer transfer = graph.transfer();
        if (transfer.status() != TransferStatus.PENDING_APPROVAL) {
            throw new IllegalStateException("Expected PENDING_APPROVAL before release but found " + transfer.status() + ".");
        }
        AuditEvent event = newEvent(
                transferId,
                transfer.latestEventHash(),
                EventType.FINAL_RELEASED,
                ActorContext.SYSTEM,
                transfer.status().name(),
                TransferStatus.APPROVED_FOR_RELEASE.name(),
                "Wire approved for release.",
                Timestamps.format(clock.instant()));
        repository.transactTerminal(transfer, TransferStatus.APPROVED_FOR_RELEASE, event, List.of());
    }

    public void handleRejectionOrTimeout(String transferId, String errorName, String cause) {
        if ("States.Timeout".equals(errorName)) {
            closeOpenGates(transferId, TransferStatus.EXPIRED, EventType.WORKFLOW_EXPIRED, ActorContext.SYSTEM, null, cause);
            return;
        }
        if (!"REJECTED_BY_APPROVER".equals(errorName)) {
            throw new IllegalStateException("Unexpected task failure routed to the rejection handler: " + errorName + " " + cause);
        }
        JsonNode payload = readCause(cause);
        String actorId = text(payload, "actorId");
        String actorRole = text(payload, "actorRole");
        String slot = text(payload, "slot");
        String gateType = text(payload, "gateType");
        String notes = text(payload, "notes");
        Role role = actorRole.isBlank() ? Role.SYSTEM : Role.valueOf(actorRole);
        closeOpenGates(
                transferId,
                TransferStatus.REJECTED,
                EventType.GATE_REJECTED,
                new ActorContext(actorId, role),
                gateType + "#" + slot,
                notes);
    }

    public void quarantine(String transferId, String errorName, String cause) {
        String notes = (errorName == null ? "UnknownError" : errorName) + ": " + (cause == null ? "" : cause);
        closeOpenGates(transferId, TransferStatus.QUARANTINED, EventType.QUARANTINED, ActorContext.SYSTEM, null, notes);
    }

    private void closeOpenGates(
            String transferId,
            TransferStatus status,
            EventType eventType,
            ActorContext actor,
            String rejectingGate,
            String notes
    ) {
        TransferGraph graph = repository.loadGraph(transferId);
        String now = Timestamps.format(clock.instant());
        List<Gate> updates = new ArrayList<>();
        for (Gate gate : graph.gates()) {
            if (gate.status() != GateStatus.PENDING) {
                continue;
            }
            boolean rejectedGate = rejectingGate != null
                    && actor != ActorContext.SYSTEM
                    && rejectingGate.equals(gate.gateType().name() + "#" + gate.slot());
            GateStatus gateStatus;
            if (status == TransferStatus.EXPIRED) {
                gateStatus = GateStatus.EXPIRED;
            } else if (rejectedGate) {
                gateStatus = GateStatus.REJECTED;
            } else {
                gateStatus = GateStatus.VOIDED;
            }
            updates.add(new Gate(
                    gate.transferId(),
                    gate.gateType(),
                    gate.slot(),
                    gate.taskToken(),
                    gate.requiredRole(),
                    gateStatus,
                    rejectedGate ? actor.userId() : null,
                    now,
                    notes));
        }
        AuditEvent event = newEvent(
                transferId,
                graph.transfer().latestEventHash(),
                eventType,
                actor,
                graph.transfer().status().name(),
                status.name(),
                notes,
                now);
        repository.transactTerminal(graph.transfer(), status, event, updates);
    }

    private void assertGateCanOpen(Transfer transfer, GateType gateType, TransferStatus target) {
        if (gateType == GateType.CALLBACK
                && transfer.status() != TransferStatus.SCREENING
                && transfer.status() != TransferStatus.PENDING_CALLBACK) {
            throw new IllegalStateException("Callback gate opened from " + transfer.status() + ".");
        }
        if (gateType == GateType.APPROVAL
                && transfer.status() != TransferStatus.SCREENING
                && transfer.status() != TransferStatus.PENDING_CALLBACK
                && transfer.status() != target) {
            throw new IllegalStateException("Approval gate opened from " + transfer.status() + ".");
        }
    }

    private Transfer ensureExecution(Transfer transfer) {
        if (transfer.executionArn() != null && !transfer.executionArn().isBlank()) {
            return transfer;
        }
        String executionArn = stepFunctions.startExecution(transfer.transferId());
        String updatedAt = Timestamps.format(clock.instant());
        try {
            repository.updateExecutionArn(transfer, executionArn, updatedAt);
        } catch (ConflictException ex) {
            Transfer fresh = repository.loadGraph(transfer.transferId()).transfer();
            if (fresh.executionArn() == null || fresh.executionArn().isBlank()) {
                throw ex;
            }
            return fresh;
        }
        return repository.loadGraph(transfer.transferId()).transfer();
    }

    private Map<String, Object> workflowOutput(Transfer transfer) {
        if (transfer.approvalTier() == null) {
            throw new IllegalStateException("Wire " + transfer.transferId() + " has no approval tier.");
        }
        return workflowOutput(transfer.transferId(), new RiskAssessment(
                transfer.riskScore(),
                transfer.riskFlags(),
                transfer.requiresCallback(),
                transfer.approvalTier()));
    }

    private Map<String, Object> workflowOutput(String transferId, RiskAssessment assessment) {
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("transferId", transferId);
        output.put("requiresCallback", assessment.requiresCallback());
        output.put("approvalTier", assessment.approvalTier().name());
        output.put("riskScore", assessment.riskScore());
        output.put("riskFlags", assessment.riskFlags());
        return output;
    }

    private String rejectionCause(ActorContext actor, Gate gate, String notes) {
        try {
            return objectMapper.writeValueAsString(Map.of(
                    "decision", "REJECT",
                    "actorId", actor.userId(),
                    "actorRole", actor.role().name(),
                    "gateType", gate.gateType().name(),
                    "slot", gate.slot(),
                    "notes", notes));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not encode the rejection.", ex);
        }
    }

    private JsonNode readCause(String cause) {
        try {
            JsonNode node = objectMapper.readTree(cause);
            if (!node.isObject() || !node.hasNonNull("actorId") || !node.hasNonNull("gateType") || !node.hasNonNull("slot")) {
                throw new IllegalStateException("Rejection cause is missing the actor or gate.");
            }
            return node;
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Rejection cause is not JSON.", ex);
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? "" : value.asText();
    }

    private AuditEvent newEvent(
            String transferId,
            String prevHash,
            EventType type,
            ActorContext actor,
            String previousStatus,
            String newStatus,
            String notes,
            String timestamp
    ) {
        String eventId = UUID.randomUUID().toString();
        String hash = HashChainService.currentHash(prevHash, transferId, type.name(), actor.userId(), newStatus, timestamp);
        return new AuditEvent(
                eventId,
                transferId,
                type,
                actor.userId(),
                actor.role().name(),
                previousStatus,
                newStatus,
                notes,
                prevHash,
                hash,
                timestamp,
                "EVENT#" + timestamp + "#" + eventId);
    }

    private void validateKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key is required.");
        }
        if (idempotencyKey.length() > 128) {
            throw new IllegalArgumentException("Idempotency-Key must be 128 characters or fewer.");
        }
    }

    private void validate(CreateTransferCommand command) {
        if (command.vendorName() == null || command.vendorName().isBlank()) {
            throw new IllegalArgumentException("Vendor name is required.");
        }
        if (command.amount() == null || command.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        if (command.amount().scale() > 2) {
            throw new IllegalArgumentException("Amount cannot have more than 2 decimal places.");
        }
        if (command.currency() == null || !command.currency().trim().matches("[A-Za-z]{3}")) {
            throw new IllegalArgumentException("Currency must be a 3-letter code.");
        }
        if (command.routingNumber() == null || !command.routingNumber().trim().matches("\\d{9}")) {
            throw new IllegalArgumentException("Routing number must be 9 digits.");
        }
        if (command.accountNumber() == null || !command.accountNumber().trim().matches("\\d{4,17}")) {
            throw new IllegalArgumentException("Account number must be 4 to 17 digits.");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
