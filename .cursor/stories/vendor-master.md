# Vendor-master redesign (tenant-scoped)

Status: **done** (implemented; awaiting parent commit)

## Goal

Vendors are isolated per desk tenant. Northstar does not see Harbor-only masters (e.g. Harbor Custody); scoring/workers resolve profiles for the **transfer’s** tenant, not a global catalog.

## Design (shipped)

1. **Platform (minimal):** Tenant-prefixed vendor keys `TENANT#{tenantId}#VENDOR#{vendorId}` / SK `BANK_PROFILE` via `TenantIsolation.vendorPartitionKey`. `putVendor` requires `TenantScope`; `findVendor` soft-misses (empty Optional) when scope unset so transfers/v1 Local SFN stays green without dual-version edits.
2. **`vendors/v2` only:** `VendorSeed.forTenant` — northstar: acme / northstar-fund / summit; harbor: harbor-custody. Seed/list scoped to calling tenant.
3. **`transfers/v2` only:** `scoreAndScreen` sets `TenantScope` from `findTenantId` before `findVendor`, clears in finally. Cross-tenant / missing vendor → empty Optional → `NEW_BENEFICIARY` scoring path.
4. **Desk:** submit/v2 seed → `/api/v2/vendors/seed`; frontend submit/v1 GC’d (FeatureSlot defaults to v2).

## Non-goals (still open)

Vendor CRUD create/update, exposing `verifiedAccountHash` in API responses, Cognito-per-tenant IdP. Retiring `vendors/v1` backend remains a separate `gc-old-version`.

## Acceptance

1. `GET /api/v2/vendors` as Northstar does not include harbor-custody; as Harbor does — covered by `VendorTenantIsolationTest`.
2. Seed idempotent per tenant — covered by same test.
3. Local in-memory and Dynamo parity for tenant vendor keys.
4. Worker/API scoring uses transfer owner’s tenant vendor row (`findTenantId` + TenantScope in transfers/v2).
5. Cross-tenant `vendorId`: scored without foreign profile match (`NEW_BENEFICIARY`).
6. `./scripts/verify-feature vendors/v2`, isolation test, `./scripts/verify` / `audit-architecture`.

## Paths

`WireApprovalRepository` (+ Dynamo/InMemory), `TenantIsolation`, `features/vendors/v2/*`, `transfers/v2/TransferWorkflowService.scoreAndScreen`, frontend submit/v2 seed, submit/v1 deleted.
