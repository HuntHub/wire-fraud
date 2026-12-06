# Story: Signed invite links (tenant + role)

Status: **ready to verify/deploy**

## Goal

Onboard via signed email links: `?invite=<token>` encodes **tenant + role + email**. User SSOs (e.g. Google), redeems the invite, Cognito groups are attached. No self-serve role picker; random SSO without invite cannot use the desk.

## Flow

1. Ops mints invite (`./scripts/mint-desk-invite --tenant harbor --role CONTROLLER --email you@gmail.com`).
2. User opens desk with `?invite=…` → SPA stores token → Continue with Google / Cognito.
3. After session exists, SPA `POST /api/v2/invites/redeem` with Bearer + invite.
4. API verifies HMAC, **requires** signed-in email == invite email, then `AdminAddUserToGroup` for `tenant_*` + `role_*`.
5. SPA refreshes tokens; desk loads with persona from groups.

## Security

- Invite is HMAC-signed (`INVITE_HMAC_SECRET`); expiry + **required** email bind.
- Redeem requires a valid Cognito JWT (identity only; role not required yet) and email match.
- Google pre-token Lambda **stops** blanket group override (invite is the gate).

## Non-goals

Email delivery service, admin UI for invites, subdomains, single-use `jti` ledger. See [GOLD_STANDARD_UPGRADES.md](../GOLD_STANDARD_UPGRADES.md).
