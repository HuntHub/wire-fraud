package com.wireapproval.shared.domain;

public record ActorContext(String userId, Role role, String tenantId) {
    public static final ActorContext SYSTEM = new ActorContext("system", Role.SYSTEM, "_system");

    public ActorContext(String userId, Role role) {
        this(userId, role, SYSTEM.tenantId());
    }
}