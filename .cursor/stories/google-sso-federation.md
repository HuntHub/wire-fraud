# Story: Google SSO federation (testable IdP path)

Status: **implemented in repo** — apply with `TF_VAR_google_oauth_client_id` / `TF_VAR_google_oauth_client_secret`, then deploy SPA.

## Goal

Sign in with Google on the hosted desk. Cognito brokers Google OAuth; our JWT still carries `tenant_*` / `role_*` so the existing API resolver is unchanged.

## Design

| Piece | Behavior |
| --- | --- |
| Cognito IdP `Google` | Enabled when `google_oauth_client_id` + `google_oauth_client_secret` are set |
| App client | `supported_identity_providers` includes `Google` |
| Pre Token Generation V2 | For Google federated users only, `groupsToOverride` → configured tenants + one role (default: both demo tenants + `CONTROLLER`) |
| Native demo users | Unchanged (alice…eve / password); Lambda no-ops for them |
| Desk UI | “Continue with Google” → Hosted UI with `identity_provider=Google` |

## Non-goals

Per-customer IdP registry UI, email-domain discovery, SCIM, pool-per-tenant.

## Operator setup (Google Cloud)

1. Google Cloud Console → APIs & Services → Credentials → OAuth 2.0 Client (Web).
2. Authorized redirect URI (exact):  
   `https://<cognito_hosted_ui_domain>/oauth2/idpresponse`  
   (terraform output `cognito_hosted_ui_domain`).
3. Authorized JS origins: CloudFront desk URL + `http://127.0.0.1:5173` if needed.
4. Apply with:  
   `TF_VAR_google_oauth_client_id=… TF_VAR_google_oauth_client_secret=…`

## Acceptance

1. With Google vars set: desk shows Continue with Google; login yields session with `role_*` + `tenant_*`.
2. API accepts the JWT (no persona headers).
3. Without Google vars: stack unchanged; only Cognito password users.
4. Users cannot pick a role in the UI.
