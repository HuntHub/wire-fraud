package com.wireapproval.features.invites.v1;

import com.wireapproval.shared.error.UnauthorizedException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InviteHmacTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-15T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void roundTripHarborController() {
        String token = InviteHmac.mint("test-secret-value", "harbor", "CONTROLLER", "you@example.com", 3600, clock);
        InviteToken invite = InviteHmac.verify("test-secret-value", token, clock);
        assertEquals("harbor", invite.tenantId());
        assertEquals("CONTROLLER", invite.role());
        assertEquals("you@example.com", invite.email());
    }

    @Test
    void rejectsMissingEmailOnMint() {
        assertThrows(
                UnauthorizedException.class,
                () -> InviteHmac.mint("test-secret-value", "harbor", "CONTROLLER", null, 3600, clock));
    }

    @Test
    void rejectsTamperedPayload() {
        String token = InviteHmac.mint("test-secret-value", "harbor", "CONTROLLER", "you@example.com", 3600, clock);
        String tampered = token.charAt(0) == 'A' ? "B" + token.substring(1) : "A" + token.substring(1);
        assertThrows(UnauthorizedException.class, () -> InviteHmac.verify("test-secret-value", tampered, clock));
    }

    @Test
    void rejectsExpired() {
        String token = InviteHmac.mint("test-secret-value", "northstar", "SUBMITTER", "ops@example.com", 1, clock);
        Clock later = Clock.fixed(Instant.parse("2026-01-15T12:00:05Z"), ZoneOffset.UTC);
        assertThrows(UnauthorizedException.class, () -> InviteHmac.verify("test-secret-value", token, later));
    }
}
