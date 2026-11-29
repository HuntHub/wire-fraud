---
name: gc-old-version
description: Safely retire and delete a superseded vN slice across frontend, backend, and infra after v(N+1) is promoted to default and zero Step Functions executions remain in flight on vN.
---

# Skill: Garbage Collect Superseded Version (`vN`)

Before deleting any `vN` slice when `v(N+1)` is the active default:

## 1. Pre-Flight Safety Checks
1. **Frontend Flag Promotion:** Confirm `<FeatureSlot>` in `frontend/src/platform/shell/App.tsx` defaults to `v(N+1)` (or no longer routes traffic to `vN`).
2. **Zero In-Flight Step Functions Executions (Mandatory for `transfers/vN`):**
   If retiring `infra/modules/transfers/vN` in an AWS environment, verify zero `RUNNING` executions exist on the `vN` state machine before removing its Lambdas or state machine:
   ```bash
   aws stepfunctions list-executions \
     --state-machine-arn "$STATE_MACHINE_ARN_VN" \
     --status-filter RUNNING \
     --query 'length(executions)'
   ```
   If the count is non-zero, **STOP**—wait for paused `waitForTaskToken` wires to complete or expire.

## 2. Delete Retired `vN` Slice Artifacts
1. Frontend: Remove `frontend/src/features/<slice>/vN/` and collapse `<FeatureSlot>` in `App.tsx` so `v(N+1)` becomes the sole mounted component.
2. Backend: Remove `backend/src/main/java/com/wireapproval/features/<slice>/vN/` and `backend/src/test/java/com/wireapproval/features/<slice>/vN/`.
3. Infra: Remove `module "<slice>_vN"` from `infra/main.tf` (and `STATE_MACHINE_ARN_VN` from `infra/api_gateway.tf`), plus `infra/modules/<slice>/vN/` and any obsolete `moved` blocks referencing `<slice>_vN`.

## 3. Update Map & Verify
1. Update `FEATURE_MAP.md` to reflect `v(N+1)` as the sole active version.
2. Run `./scripts/verify` and `./scripts/verify-ui`.
