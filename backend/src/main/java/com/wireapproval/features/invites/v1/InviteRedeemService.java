package com.wireapproval.features.invites.v1;

import com.wireapproval.platform.identity.CognitoGroupAssigner;
import com.wireapproval.platform.identity.CognitoJwtClaimsParser;
import com.wireapproval.shared.error.UnauthorizedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Objects;

@Service
public class InviteRedeemService {
    private final CognitoGroupAssigner groups;
    private final Clock clock;
    private final String hmacSecret;

    public InviteRedeemService(
            CognitoGroupAssigner groups,
            Clock clock,
            @Value("${wire.invite.hmac-secret:}") String hmacSecret
    ) {
        this.groups = groups;
        this.clock = clock;
        this.hmacSecret = hmacSecret == null || hmacSecret.isBlank()
                ? Objects.toString(System.getenv("INVITE_HMAC_SECRET"), "")
                : hmacSecret;
    }

    public RedeemedInvite redeem(String authorizationHeader, String inviteToken) {
        String username = CognitoJwtClaimsParser.tryUserId(authorizationHeader)
                .orElseThrow(() -> new UnauthorizedException("Cognito identity is required to redeem an invite."));
        InviteToken invite = InviteHmac.verify(hmacSecret, inviteToken, clock);
        String inviteEmail = InviteHmac.normalizeEmail(invite.email());
        String accountEmail = CognitoJwtClaimsParser.tryEmail(authorizationHeader)
                .map(InviteHmac::normalizeEmail)
                .or(() -> groups.findEmail(username).map(InviteHmac::normalizeEmail))
                .orElse(null);
        if (inviteEmail == null || accountEmail == null || !inviteEmail.equals(accountEmail)) {
            throw new UnauthorizedException("Invite email does not match the signed-in account.");
        }
        groups.ensureGroups(username, invite.tenantId(), invite.role());
        return new RedeemedInvite(invite.tenantId(), invite.role(), invite.jti());
    }

    public record RedeemedInvite(String tenantId, String role, String jti) {
    }
}
