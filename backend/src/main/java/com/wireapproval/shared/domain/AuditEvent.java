package com.wireapproval.shared.domain;

public record AuditEvent(
        String eventId,
        String transferId,
        EventType eventType,
        String actorId,
        String actorRole,
        String previousStatus,
        String newStatus,
        String notes,
        String prevEventHash,
        String currentHash,
        String timestamp,
        String sortKey
) {
}
