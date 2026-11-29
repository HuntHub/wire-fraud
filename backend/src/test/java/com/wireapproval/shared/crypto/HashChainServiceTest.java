package com.wireapproval.shared.crypto;

import com.wireapproval.shared.domain.AuditEvent;
import com.wireapproval.shared.domain.EventType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HashChainServiceTest {
    @Test
    void linkedEventsVerify() {
        AuditEvent first = event(HashChainService.GENESIS, EventType.WIRE_SUBMITTED, "alice", "INITIATED", "2026-11-16T15:00:00.000Z", "event-1");
        AuditEvent second = event(first.currentHash(), EventType.RISK_SCORED, "system", "SCREENING", "2026-11-16T15:00:01.000Z", "event-2");

        assertTrue(HashChainService.verify(List.of(first, second)));
    }

    @Test
    void mutatingAHashedFieldBreaksVerification() {
        AuditEvent first = event(HashChainService.GENESIS, EventType.WIRE_SUBMITTED, "alice", "INITIATED", "2026-11-16T15:00:00.000Z", "event-1");
        AuditEvent tampered = new AuditEvent(
                first.eventId(),
                first.transferId(),
                first.eventType(),
                first.actorId(),
                first.actorRole(),
                first.previousStatus(),
                "QUARANTINED",
                first.notes(),
                first.prevEventHash(),
                first.currentHash(),
                first.timestamp(),
                first.sortKey());

        assertFalse(HashChainService.verify(List.of(tampered)));
    }

    @Test
    void aBrokenLinkBetweenEventsFailsVerification() {
        AuditEvent first = event(HashChainService.GENESIS, EventType.WIRE_SUBMITTED, "alice", "INITIATED", "2026-11-16T15:00:00.000Z", "event-1");
        AuditEvent second = event(HashChainService.GENESIS, EventType.RISK_SCORED, "system", "SCREENING", "2026-11-16T15:00:01.000Z", "event-2");

        assertFalse(HashChainService.verify(List.of(first, second)));
    }

    private static AuditEvent event(
            String prev,
            EventType type,
            String actorId,
            String newStatus,
            String timestamp,
            String eventId
    ) {
        String hash = HashChainService.currentHash(prev, "transfer-1", type.name(), actorId, newStatus, timestamp);
        return new AuditEvent(
                eventId,
                "transfer-1",
                type,
                actorId,
                "SUBMITTER",
                "NONE",
                newStatus,
                null,
                prev,
                hash,
                timestamp,
                "EVENT#" + timestamp + "#" + eventId);
    }
}
