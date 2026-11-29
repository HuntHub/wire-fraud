package com.wireapproval.shared.crypto;

import com.wireapproval.shared.domain.AuditEvent;

import java.util.List;

public final class HashChainService {
    public static final String GENESIS = "GENESIS";

    private HashChainService() {
    }

    public static String currentHash(
            String prevEventHash,
            String transferId,
            String eventType,
            String actorId,
            String newStatus,
            String timestamp
    ) {
        String payload = prevEventHash + "|" + transferId + "|" + eventType + "|" + actorId + "|" + newStatus + "|" + timestamp;
        return AccountFingerprint.sha256(payload);
    }

    public static boolean verify(List<AuditEvent> chronological) {
        if (chronological.isEmpty()) {
            return false;
        }
        String previous = GENESIS;
        for (AuditEvent event : chronological) {
            if (!previous.equals(event.prevEventHash())) {
                return false;
            }
            String expected = currentHash(
                    event.prevEventHash(),
                    event.transferId(),
                    event.eventType().name(),
                    event.actorId(),
                    event.newStatus(),
                    event.timestamp());
            if (!expected.equals(event.currentHash())) {
                return false;
            }
            previous = event.currentHash();
        }
        return true;
    }
}
