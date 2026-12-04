# Phase 1: Multi-tenant spine

Status: **implemented** (`./scripts/verify` + `verify-ui` happy passed)

## Goal

Every wire is owned by a `tenantId`. List/get/create from the desk are isolated per tenant. Two demo tenants on the desk prove Alice@Northstar cannot see wires from Harbor.

## Non-goals (later phases)

Policy packs, vendor-master redesign, external ACL connectors, Cognito-per-tenant IdP.

## Design

| Layer | Change |
| --- | --- |
| `ActorContext` | Add `tenantId` (SYSTEM uses `_system`) |
| `RequestIdentityResolver` | Sole reader of `X-Tenant-Id` (with user/role). Required for desk callers. |
| Persistence | Dynamo `GSI1PK = TENANT#{tenantId}#TRANSFERS`; idempotency `IDEMPOTENCY#{tenantId}#{key}`; METADATA stores `tenantId`. In-memory mirrors. |
| HTTP API | **transfers/v1** (desk default) create/list/get/decide enforce tenant. Workers (SYSTEM) load by id without tenant header. |
| transfers/v2 | Untouched this change (one-version rule). Still global until a follow-up. |
| Desk | Tenant switcher (Northstar / Harbor); `httpClient` sends `x-tenant-id`. Query keys include tenant. |

## Acceptance

1. Create wire as Northstar → appears in Northstar queue only.
2. Switch to Harbor → empty (or Harbor-only) queue; Northstar wire not listed.
3. Direct get of Northstar `transferId` as Harbor → 404.
4. `./scripts/verify` green; ArchUnit still confines tenant header to `RequestIdentityResolver`.
5. `./scripts/verify-ui` happy path still passes (default tenant Northstar).

## Proof

Integration test: two tenants create + list isolation. Optional UI probe later.
