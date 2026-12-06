package com.wireapproval.features.invites.v1;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v2/invites")
public class InviteController {
    private final InviteRedeemService invites;

    public InviteController(InviteRedeemService invites) {
        this.invites = invites;
    }

    @PostMapping("/redeem")
    @ResponseStatus(HttpStatus.OK)
    public RedeemResponse redeem(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody RedeemRequest body
    ) {
        InviteRedeemService.RedeemedInvite redeemed =
                invites.redeem(authorization, body == null ? null : body.inviteToken());
        return new RedeemResponse(redeemed.tenantId(), redeemed.role(), redeemed.jti());
    }

    public record RedeemRequest(String inviteToken) {
    }

    public record RedeemResponse(String tenantId, String role, String jti) {
    }
}
