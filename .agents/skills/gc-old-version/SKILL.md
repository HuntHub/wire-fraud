---
name: gc-old-version
description: Safely retire and delete a superseded vN slice across frontend, backend, and infra with zero edits to platform/ after v(N+1) is ready to serve as baseline and zero Step Functions executions remain in flight on vN.
---

# Skill: Garbage Collect Superseded Version (`vN`)

Retiring a superseded `vN` slice is a pure directory/module deletion—**zero edits to `platform/` or `shared/`**.

## 1. Pre-Flight Safety Checks
1. **Confirm `v(N+1)` exists and passes verification:** Run `./scripts/verify-feature <slice>/v<N+1>`.
2. **Zero In-Flight Step Functions Executions (Mandatory for `transfers/vN`):**
   Before removing `infra/modules/transfers/vN` in an AWS environment, verify zero `RUNNING` executions exist on the `vN` state machine:
   ```bash
   aws stepfunctions list-executions \
     --state-machine-arn "$STATE_MACHINE_ARN_VN" \
     --status-filter RUNNING \
     --query 'length(executions)'
   ```
   If the count is non-zero, **STOP**—wait for paused 24-hour `waitForTaskToken` wires on `vN` to complete or expire.

## 2. Delete Retired `vN` Slice Artifacts (Zero Platform Edits)
1. **Frontend:** Delete `frontend/src/features/<slice>/vN/`.
   - `FeatureSlot.tsx` automatically promotes the next lowest surviving version (`v(N+1)`) on disk to the default baseline, and `DeskShell.tsx` automatically hides the version toggle pill once only one version remains.
2. **Backend:** Delete `backend/src/main/java/com/wireapproval/features/<slice>/vN/` and `backend/src/test/java/com/wireapproval/features/<slice>/vN/`.
3. **Infra:** Remove `module "<slice>_vN"` from `infra/main.tf` (update `infra/outputs.tf` if `state_machine_arn` referenced `transfers_vN`), delete `infra/modules/<slice>/vN/`, and remove any obsolete `moved` blocks referencing `<slice>_vN`.

## 3. Update Map & Verify
1. Update `FEATURE_MAP.md` to list `v(N+1)` as the active baseline version.
2. Run `./scripts/verify` and `./scripts/verify-ui`.
