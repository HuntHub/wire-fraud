# Cognito actor from token (tenant phase 2a)

Status: **implemented** (needs Terraform apply + backend/SPA deploy to go live)

## Goal

On the hosted desk, caller identity (user id + role) comes from the Cognito JWT only. Persona headers (`X-User-Id` / `X-User-Role`) must not override a Cognito session. Local `@Profile("local")` keeps the persona switcher.

## Design

| Layer | Change |
| --- | --- |
| Cognito groups | Add `role_<ROLE>` groups (e.g. `role_SUBMITTER`). Keep `tenant_<id>` allow-list. |
| Cognito users | Demo users `alice`…`eve` each in both tenant groups + one role group; `desk-operator` → `role_CONTROLLER`. |
| `RequestIdentityResolver` | Cognito path: ignore persona headers; require `role_*` in token (or `custom:role`). |
| Desk UI | When Cognito session present: show signed-in actor (no persona radios); stop sending persona headers. |
| Local | Unchanged: persona radios + required `X-Tenant-Id`. |

## Non-goals (later)

Per-customer User Pools / federated IdPs, removing Hosted UI demo users, migrating custom attribute schema on the existing pool.

## Acceptance

1. Cognito JWT + spoofed `X-User-Role: VP_FINANCE` still resolves the token role.
2. Cognito JWT without `role_*` → 401.
3. Local persona headers still work without Bearer.
4. Hosted desk hides persona switcher; identity matches Cognito username/role.
5. `./scripts/verify` green; live smoke: login as `carol`, approve a gate.
