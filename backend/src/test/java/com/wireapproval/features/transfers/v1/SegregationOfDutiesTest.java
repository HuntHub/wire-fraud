package com.wireapproval.features.transfers.v1;

import com.wireapproval.shared.domain.ActorContext;
import com.wireapproval.shared.domain.Gate;
import com.wireapproval.shared.domain.GateStatus;
import com.wireapproval.shared.domain.GateType;
import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.domain.Transfer;
import com.wireapproval.shared.error.SodViolationException;
import com.wireapproval.shared.testing.WireDomainFactories;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SegregationOfDutiesTest {
    @Test
    void submitterCannotApproveTheirOwnWire() {
        Transfer transfer = WireDomainFactories.buildTransfer("alice", new BigDecimal("150000.00"));
        Gate gate = WireDomainFactories.buildGate(transfer.transferId(), GateType.APPROVAL, "SLOT_1", Role.FINANCE_MANAGER, GateStatus.PENDING, null);

        SodViolationException ex = assertThrows(
                SodViolationException.class,
                () -> SegregationOfDuties.check(new ActorContext("alice", Role.FINANCE_MANAGER, "northstar"), transfer, gate, List.of(gate)));

        assertEquals("The person who submitted the wire cannot sign it.", ex.getMessage());
    }

    @Test
    void onePersonCannotSignBothParallelSlots() {
        Transfer transfer = WireDomainFactories.buildTransfer("alice", new BigDecimal("150000.00"));
        Gate controller = WireDomainFactories.buildGate(transfer.transferId(), GateType.APPROVAL, "SLOT_1", Role.CONTROLLER, GateStatus.APPROVED, "dave");
        Gate vp = WireDomainFactories.buildGate(transfer.transferId(), GateType.APPROVAL, "SLOT_2", Role.VP_FINANCE, GateStatus.PENDING, null);

        SodViolationException ex = assertThrows(
                SodViolationException.class,
                () -> SegregationOfDuties.check(new ActorContext("dave", Role.VP_FINANCE, "northstar"), transfer, vp, List.of(controller, vp)));

        assertEquals("The same person cannot decide more than one gate on a wire.", ex.getMessage());
    }

    @Test
    void roleMustMatchTheGate() {
        Transfer transfer = WireDomainFactories.buildTransfer("alice", new BigDecimal("150000.00"));
        Gate gate = WireDomainFactories.buildGate(transfer.transferId(), GateType.APPROVAL, "SLOT_2", Role.CONTROLLER, GateStatus.PENDING, null);

        assertThrows(
                SodViolationException.class,
                () -> SegregationOfDuties.check(new ActorContext("carol", Role.FINANCE_MANAGER, "northstar"), transfer, gate, List.of(gate)));
    }

    @Test
    void aDifferentPersonWithTheRequiredRoleCanSign() {
        Transfer transfer = WireDomainFactories.buildTransfer("alice", new BigDecimal("150000.00"));
        Gate gate = WireDomainFactories.buildGate(transfer.transferId(), GateType.APPROVAL, "SLOT_1", Role.FINANCE_MANAGER, GateStatus.PENDING, null);

        assertDoesNotThrow(() -> SegregationOfDuties.check(
                new ActorContext("carol", Role.FINANCE_MANAGER, "northstar"),
                transfer,
                gate,
                List.of(gate)));
    }
}
