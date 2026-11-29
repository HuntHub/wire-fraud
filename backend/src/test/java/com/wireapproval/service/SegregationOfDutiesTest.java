package com.wireapproval.service;

import com.wireapproval.domain.ActorContext;
import com.wireapproval.domain.Gate;
import com.wireapproval.domain.GateStatus;
import com.wireapproval.domain.GateType;
import com.wireapproval.domain.Role;
import com.wireapproval.domain.Transfer;
import com.wireapproval.domain.TransferStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SegregationOfDutiesTest {
    @Test
    void submitterCannotApproveTheirOwnWire() {
        Transfer transfer = transfer("alice");
        Gate gate = gate(GateType.APPROVAL, "SLOT_1", Role.FINANCE_MANAGER, GateStatus.PENDING, null);

        SodViolationException ex = assertThrows(
                SodViolationException.class,
                () -> SegregationOfDuties.check(new ActorContext("alice", Role.FINANCE_MANAGER), transfer, gate, List.of(gate)));

        assertEqualsMessage(ex, "The person who submitted the wire cannot sign it.");
    }

    @Test
    void onePersonCannotSignBothParallelSlots() {
        Transfer transfer = transfer("alice");
        Gate controller = gate(GateType.APPROVAL, "SLOT_1", Role.CONTROLLER, GateStatus.APPROVED, "dave");
        Gate vp = gate(GateType.APPROVAL, "SLOT_2", Role.VP_FINANCE, GateStatus.PENDING, null);

        SodViolationException ex = assertThrows(
                SodViolationException.class,
                () -> SegregationOfDuties.check(new ActorContext("dave", Role.VP_FINANCE), transfer, vp, List.of(controller, vp)));

        assertEqualsMessage(ex, "The same person cannot decide more than one gate on a wire.");
    }

    @Test
    void roleMustMatchTheGate() {
        Transfer transfer = transfer("alice");
        Gate gate = gate(GateType.APPROVAL, "SLOT_2", Role.CONTROLLER, GateStatus.PENDING, null);

        assertThrows(
                SodViolationException.class,
                () -> SegregationOfDuties.check(new ActorContext("carol", Role.FINANCE_MANAGER), transfer, gate, List.of(gate)));
    }

    @Test
    void aDifferentPersonWithTheRequiredRoleCanSign() {
        Transfer transfer = transfer("alice");
        Gate gate = gate(GateType.APPROVAL, "SLOT_1", Role.FINANCE_MANAGER, GateStatus.PENDING, null);

        assertDoesNotThrow(() -> SegregationOfDuties.check(
                new ActorContext("carol", Role.FINANCE_MANAGER),
                transfer,
                gate,
                List.of(gate)));
    }

    private static void assertEqualsMessage(SodViolationException ex, String message) {
        org.junit.jupiter.api.Assertions.assertEquals(message, ex.getMessage());
    }

    private static Transfer transfer(String submittedBy) {
        return new Transfer(
                "transfer-1",
                "acme-capital",
                "Acme Capital LP",
                new BigDecimal("150000.00"),
                "USD",
                "021000021",
                "****3001",
                "hash",
                submittedBy,
                TransferStatus.PENDING_APPROVAL,
                50,
                List.of("HIGH_VALUE_OVER_100K"),
                com.wireapproval.domain.ApprovalTier.DUAL_PARALLEL,
                true,
                "arn",
                "hash-1",
                3,
                "2026-11-16T15:00:00.000Z",
                "2026-11-16T15:00:00.000Z");
    }

    private static Gate gate(GateType type, String slot, Role role, GateStatus status, String resolvedBy) {
        return new Gate("transfer-1", type, slot, "token", role, status, resolvedBy, null, null);
    }
}
