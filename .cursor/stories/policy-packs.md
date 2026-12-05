# Policy packs (tenant-scoped risk)

Status: **implemented** on `transfers/v2`

## Goal

Harbor and Northstar use different amount bands when scoring wires on the v2 engine.

| Tenant | Medium band | High / callback |
| --- | --- | --- |
| Northstar | ≥ $20k | > $100k |
| Harbor | ≥ $10k | > $50k |

## Design

- `TenantPolicyPacks` in `features/transfers/v2` maps `tenantId` → `RiskPolicy`.
- `RiskScoringService` resolves the pack per `score(..., tenantId)`.
- Workers load tenant via `WireApprovalRepository.findTenantId` (METADATA / in-memory map).
- Submit v2 live preview mirrors the same thresholds from `policyPacks.ts`.

## Non-goals

- Persisted editable packs in Dynamo (code registry for now).
- Changing `transfers/v1` thresholds.
- Cognito-per-tenant IdP.
