---
name: new-feature-version
description: Evolve an existing wire-approval slice (submit, queue, dossier, transfers, or vendors) into an isolated v(N+1) implementation across frontend, backend, and/or infra without mutating in-flight vN behavior.
---

# Skill: Create New Feature Version (`vN` -> `v(N+1)`)

Never mutate an active `v1` slice in place for major UX, API contract, risk-model, or Step Functions ASL workflow changes. Clone and evolve `v2` side-by-side:

## 1. Frontend Slice (`frontend/src/features/<slice>/v2/`)
1. Copy `frontend/src/features/<slice>/v1/` to `frontend/src/features/<slice>/v2/` (if the UI contract or view changes).
2. Implement `v2` inside `v2/` with **zero imports from `v1/`** (enforced by `.dependency-cruiser.cjs`).
3. Register `v2` in `frontend/src/platform/shell/App.tsx` via `<FeatureSlot flag="<slice>_v2" v1={<...V1 />} v2={<...V2 />} />`.
4. Verify in Playwright using `http://127.0.0.1:15173/?flags=<slice>_v2`.

## 2. Backend Slice (`backend/src/main/java/com/wireapproval/features/<slice>/v2/`)
1. Copy `features/<slice>/v1/` to `features/<slice>/v2/` and update package declarations to `com.wireapproval.features.<slice>.v2`.
2. Expose controllers under `@RequestMapping("/api/v2/<slice>")` and wire any state machine bean to `STATE_MACHINE_ARN_V2`.
3. Never import `com.wireapproval.features.<slice>.v1..` (enforced by `ArchitectureBoundariesTest`). Shared domain records stay in `com.wireapproval.shared.domain`.
4. Mirror corresponding tests in `backend/src/test/java/com/wireapproval/features/<slice>/v2/`.

## 3. Infrastructure Module (`infra/modules/<slice>/v2/`)
1. Copy `infra/modules/<slice>/v1/` to `infra/modules/<slice>/v2/`.
2. Instantiate `module "<slice>_v2"` in `infra/main.tf` with `version_tag = "v2"` and `name_suffix = "-v2"` alongside `module "<slice>_v1"`, and pass `STATE_MACHINE_ARN_V2` to `aws_lambda_function.api` in `infra/api_gateway.tf`.
3. Keep `module "<slice>_v1"` deployed so paused 24-hour `waitForTaskToken` executions on `WireApprovalStateMachine` complete cleanly.

## 4. Document & Verify
1. Update `FEATURE_MAP.md` with the new `v2` slice row and flag name.
2. Run `./scripts/verify-feature <slice>/v2`, `./scripts/verify`, and `./scripts/verify-ui`.
