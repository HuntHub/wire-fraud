package com.wireapproval.features.invites.v1;

record InviteToken(
        int v,
        String tenantId,
        String role,
        String email,
        long exp,
        String jti
) {
}
