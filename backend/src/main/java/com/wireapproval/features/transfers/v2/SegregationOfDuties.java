package com.wireapproval.features.transfers.v2;

import com.wireapproval.shared.domain.ActorContext;
import com.wireapproval.shared.domain.Gate;
import com.wireapproval.shared.domain.Transfer;
import com.wireapproval.shared.error.SodViolationException;

import java.util.List;

public final class SegregationOfDuties {
    private SegregationOfDuties() {
    }

    public static void check(ActorContext actor, Transfer transfer, Gate gate, List<Gate> gates) {
        if (actor.userId().equals(transfer.submittedBy())) {
            throw new SodViolationException("The person who submitted the wire cannot sign it.");
        }
        for (Gate other : gates) {
            if (other.gateType() == gate.gateType() && other.slot().equals(gate.slot())) {
                continue;
            }
            if (actor.userId().equals(other.resolvedBy())) {
                throw new SodViolationException("The same person cannot decide more than one gate on a wire.");
            }
        }
        if (actor.role() != gate.requiredRole()) {
            throw new SodViolationException("This gate requires " + gate.requiredRole().name() + ".");
        }
    }
}
