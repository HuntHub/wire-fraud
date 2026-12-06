# Gold-standard upgrades (deferred)

Wire Desk’s current paths are **intentionally good enough** for a demo / early desk. This file records what would make each area production gold-standard. Do not treat these as open bugs.

## Onboarding & invites (v1)

**Today:** HMAC invite (`tenant` + `role` + **required `email`** + `exp` + `jti`); SSO → `POST /api/v2/invites/redeem` → Cognito `tenant_*` / `role_*` → token refresh. Mint via `./scripts/mint-desk-invite`.

| Upgrade | Why |
| --- | --- |
| Persist redeemed `jti` (single-use) | Stop replay until expiry |
| Revocation list / mint kill-switch | Invalidate before redeem |
| Audited mint API (who invited whom) | Ops accountability |
| Trusted email send (SES/etc.) | Don’t rely on pasted URLs |
| Admin UI for invites | Replace CLI for day-to-day ops |

## Identity & SSO

**Today:** One Cognito user pool; optional Google IdP; demo password users (`alice`…`eve`); Hosted UI; groups are authority after redeem. Pre-token Lambda is a no-op (no blanket Google role).

| Upgrade | Why |
| --- | --- |
| SCIM / IdP group sync | Lifecycle beyond day-0 invite |
| Per-customer IdP (or pool-per-tenant) | Enterprise federation |
| Email-domain → tenant discovery | Reduce invite ops for large orgs |
| MFA / conditional access policies | Harder account takeover |
| Retire demo password personas on hosted | Shrink attack surface |

## Multi-tenant

**Today:** Hardcoded `northstar` / `harbor`; `X-Tenant-Id` is selection within JWT `tenant_*` allow-list; vendor rows and policy packs are tenant-scoped.

| Upgrade | Why |
| --- | --- |
| Tenant registry (create/suspend) | Real customer onboarding |
| Subdomain or path as UX only (IdP/invite still authority) | Cleaner desk URLs |
| Per-tenant secrets / KMS keys | Blast-radius isolation |
| Cross-tenant admin break-glass with audit | Support without soft tenancy |

## Secrets & invite crypto

**Today:** `INVITE_HMAC_SECRET` in Lambda env (`random_password`); HMAC-SHA256 over invite payload.

| Upgrade | Why |
| --- | --- |
| Secrets Manager + rotation | No long-lived env secret |
| Asymmetric invite signing (or short-lived mint credentials) | Limit blast if ops laptop leaks CLI env |

## Audit & retention

**Today:** SHA-256 hash chain on every transition; stream archiver → S3 Object Lock (governance, **3-day** retention in this stack).

| Upgrade | Why |
| --- | --- |
| Longer compliance retention + compliance Object Lock mode | Real WORM posture |
| External SIEM / immutability attestation | Independent verification |
| Hash-chain verify job on a schedule | Catch drift without waiting for read path |

## Workflow / callbacks

**Today:** Risk scoring + Step Functions waits; callback gate uses **phone already on vendor master** (no number-from-email). No live telephony.

| Upgrade | Why |
| --- | --- |
| Integrated callback dialer / recorded call artifacts | Proof of contact |
| Out-of-band challenge codes | Stronger BEC resistance |
| Customer-configurable policy packs (UI) | Less code change per tenant |

## Local vs hosted

**Today:** `@Profile("local")` persona switcher + in-memory SFN/repo; hosted Cognito JWT only.

| Upgrade | Why |
| --- | --- |
| Local Cognito/dev pool parity | Fewer “works local only” gaps |
| Contract tests that assert local adapters match AWS semantics | Stronger Local Parity rule |

## Explicitly strong already (not upgrade targets)

Segregation of Duties enforcement, `RequestIdentityResolver` exclusivity, zero `taskToken` in responses, feature-forward version isolation, tenant allow-list from token (not spoofable header alone).
