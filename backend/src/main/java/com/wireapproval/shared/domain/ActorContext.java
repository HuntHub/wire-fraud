package com.wireapproval.shared.domain;

public record ActorContext(String userId, Role role) {
    public static final ActorContext SYSTEM = new ActorContext("system", Role.SYSTEM);
}
