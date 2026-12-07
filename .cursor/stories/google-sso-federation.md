# Story: Google SSO federation (testable IdP path)

Status: **implemented in repo** — credentials in SSM (`./scripts/seed-google-sso-ssm`); optional `TF_VAR_google_oauth_*` overrides only. Empty env vars must not destroy the IdP.

## Goal

Sign in with Google on the hosted desk. Cognito brokers Google OAuth; our JWT still carries `tenant_*` / `role_*` so the existing API resolver is unchanged.

## Design

| Piece | Behavior |
| --- | --- |
| Cognito IdP `Google` | Enabled when `google_oauth_client_id` + `google_oauth_client_secret` are set |
| App client | `supported_identity_providers` includes `Google` |
| Pre Token Generation V2 | No-op — role/tenant come from **signed invite redeem**, not blanket Google mapping |
| Native demo users | Unchanged (alice…eve / password) |
| Desk UI | “Continue with Google” → Hosted UI with `identity_provider=Google` |

## Non-goals

Per-customer IdP registry UI, email-domain discovery, SCIM, pool-per-tenant. See [GOLD_STANDARD_UPGRADES.md](../GOLD_STANDARD_UPGRADES.md).

## Operator setup (Google Cloud)

1. Google Cloud Console → APIs & Services → Credentials → OAuth 2.0 Client (Web).
2. Authorized redirect URI (exact):  
   `https://<cognito_hosted_ui_domain>/oauth2/idpresponse`  
   (terraform output `cognito_hosted_ui_domain`).
3. Authorized JS origins: CloudFront desk URL + `http://127.0.0.1:5173` if needed.
4. Apply with:  
   `./scripts/seed-google-sso-ssm` (or one-time `TF_VAR_google_oauth_*` then seed)

## Acceptance

1. With Google vars set: desk shows Continue with Google.
2. Google alone (no invite) does not yield a desk persona; email-bound invite redeem attaches `role_*` + `tenant_*`.
3. API accepts the JWT (no persona headers).
4. Without Google vars: stack unchanged; only Cognito password users.
5. Users cannot pick a role in the UI.
