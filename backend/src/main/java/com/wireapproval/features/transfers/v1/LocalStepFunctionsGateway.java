package com.wireapproval.features.transfers.v1;

import com.wireapproval.platform.integrations.StepFunctionsGateway;
import com.wireapproval.platform.persistence.WireApprovalRepository;
import com.wireapproval.shared.domain.ApprovalTier;
import com.wireapproval.shared.domain.GateStatus;
import com.wireapproval.shared.domain.GateType;
import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.domain.TransferGraph;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;

public class LocalStepFunctionsGateway implements StepFunctionsGateway, AutoCloseable {
    private record TokenBinding(String transferId, GateType gateType, String slot) {
    }

    private final WireApprovalRepository repository;
    private final Supplier<TransferWorkflowService> workflowSupplier;
    private final Map<String, String> executions = new ConcurrentHashMap<>();
    private final Map<String, TokenBinding> activeTokens = new ConcurrentHashMap<>();
    private final Set<CompletableFuture<Void>> inFlight = ConcurrentHashMap.newKeySet();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public LocalStepFunctionsGateway(
            WireApprovalRepository repository,
            Supplier<TransferWorkflowService> workflowSupplier
    ) {
        this.repository = repository;
        this.workflowSupplier = workflowSupplier;
    }

    @Override
    public String startExecution(String transferId) {
        String arn = "arn:aws:states:local:000000000000:execution:wire-approval-v1:" + transferId;
        if (executions.putIfAbsent(transferId, arn) != null) {
            return arn;
        }
        CompletableFuture<Void> future = CompletableFuture.runAsync(() -> runInitialStates(transferId), executor);
        inFlight.add(future);
        future.whenComplete((ignored, error) -> inFlight.remove(future));
        return arn;
    }

    @Override
    public void sendSuccess(String taskToken, Map<String, Object> output) {
        TokenBinding binding = activeTokens.remove(taskToken);
        if (binding == null) {
            throw new IllegalStateException("Unknown or already consumed task token.");
        }
        stepTransitionTick();
        TransferWorkflowService workflow = workflowSupplier.get();
        try {
            TransferGraph graph = repository.loadGraph(binding.transferId());
            ApprovalTier tier = graph.transfer().approvalTier();
            if (tier == null) {
                workflow.quarantine(binding.transferId(), "UnknownApprovalTier", "approvalTier was null");
                return;
            }
            if (binding.gateType() == GateType.CALLBACK) {
                openTierGates(workflow, binding.transferId(), tier);
                return;
            }
            switch (tier) {
                case SINGLE -> workflow.finalizeRelease(binding.transferId());
                case DUAL_SEQUENTIAL -> {
                    if ("SLOT_1".equals(binding.slot())) {
                        openGateWithToken(workflow, binding.transferId(), GateType.APPROVAL, "SLOT_2", Role.CONTROLLER);
                    } else {
                        workflow.finalizeRelease(binding.transferId());
                    }
                }
                case DUAL_PARALLEL -> {
                    boolean bothApproved = graph.gates().stream()
                            .filter(gate -> gate.gateType() == GateType.APPROVAL)
                            .count() == 2
                            && graph.gates().stream()
                            .filter(gate -> gate.gateType() == GateType.APPROVAL)
                            .allMatch(gate -> gate.status() == GateStatus.APPROVED);
                    if (bothApproved) {
                        workflow.finalizeRelease(binding.transferId());
                    }
                }
            }
        } catch (RuntimeException ex) {
            workflow.quarantine(binding.transferId(), ex.getClass().getSimpleName(), ex.getMessage());
        }
    }

    @Override
    public void sendFailure(String taskToken, String error, String cause) {
        TokenBinding binding = activeTokens.remove(taskToken);
        if (binding == null) {
            throw new IllegalStateException("Unknown or already consumed task token.");
        }
        activeTokens.entrySet().removeIf(entry -> entry.getValue().transferId().equals(binding.transferId()));
        stepTransitionTick();
        TransferWorkflowService workflow = workflowSupplier.get();
        try {
            if ("REJECTED_BY_APPROVER".equals(error) || "States.Timeout".equals(error)) {
                workflow.handleRejectionOrTimeout(binding.transferId(), error, cause);
            } else {
                workflow.quarantine(binding.transferId(), error, cause);
            }
        } catch (RuntimeException ex) {
            workflow.quarantine(binding.transferId(), ex.getClass().getSimpleName(), ex.getMessage());
        }
    }

    public void awaitIdle() {
        CompletableFuture<?>[] snapshot = inFlight.toArray(CompletableFuture<?>[]::new);
        if (snapshot.length > 0) {
            CompletableFuture.allOf(snapshot).orTimeout(5, TimeUnit.SECONDS).join();
        }
    }

    @Override
    public void close() {
        executor.close();
    }

    private void runInitialStates(String transferId) {
        awaitExecutionArnRecorded(transferId);
        stepTransitionTick();
        TransferWorkflowService workflow = workflowSupplier.get();
        try {
            Map<String, Object> scored = workflow.scoreAndScreen(transferId);
            stepTransitionTick();
            boolean requiresCallback = Boolean.TRUE.equals(scored.get("requiresCallback"));
            ApprovalTier tier = ApprovalTier.valueOf(String.valueOf(scored.get("approvalTier")));
            if (requiresCallback) {
                openGateWithToken(workflow, transferId, GateType.CALLBACK, "PRIMARY", Role.CALLBACK_OFFICER);
            } else {
                openTierGates(workflow, transferId, tier);
            }
        } catch (RuntimeException ex) {
            workflow.quarantine(transferId, ex.getClass().getSimpleName(), ex.getMessage());
        }
    }

    private void awaitExecutionArnRecorded(String transferId) {
        long deadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (System.nanoTime() < deadlineNanos) {
            boolean ready = repository.findTransfer(transferId)
                    .map(transfer -> transfer.executionArn() != null && !transfer.executionArn().isBlank())
                    .orElse(false);
            if (ready) {
                return;
            }
            Thread.onSpinWait();
        }
    }

    private void openTierGates(TransferWorkflowService workflow, String transferId, ApprovalTier tier) {
        switch (tier) {
            case SINGLE, DUAL_SEQUENTIAL ->
                    openGateWithToken(workflow, transferId, GateType.APPROVAL, "SLOT_1", Role.FINANCE_MANAGER);
            case DUAL_PARALLEL -> {
                openGateWithToken(workflow, transferId, GateType.APPROVAL, "SLOT_1", Role.CONTROLLER);
                openGateWithToken(workflow, transferId, GateType.APPROVAL, "SLOT_2", Role.VP_FINANCE);
            }
        }
    }

    private void openGateWithToken(
            TransferWorkflowService workflow,
            String transferId,
            GateType gateType,
            String slot,
            Role requiredRole
    ) {
        String token = "local-v1-token-" + UUID.randomUUID();
        activeTokens.put(token, new TokenBinding(transferId, gateType, slot));
        workflow.openGate(transferId, gateType, slot, requiredRole, token);
    }

    private static void stepTransitionTick() {
        LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(2));
    }
}
