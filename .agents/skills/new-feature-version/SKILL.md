---
name: new-feature-version
description: Evolve an existing wire-approval slice (submit, queue, dossier, transfers, or vendors) or add a new slice at v(N+1) across frontend, backend, and/or infra with zero edits to platform/ or shared/.
---

# Skill: Create New Feature Version (`vN` -> `v(N+1)`)

Never mutate an active `vN` slice in place for major UX, API contract, risk-model, or Step Functions ASL changes, and **do not edit `platform/` or `shared/`** unless introducing a genuinely cross-cutting primitive.

## 1. Frontend Slice (`frontend/src/features/<slice>/v<N+1>/`) — Zero Platform Edits
1. Copy `frontend/src/features/<slice>/v<N>/` to `frontend/src/features/<slice>/v<N+1>/` (or create `frontend/src/features/<new-slice>/v1/index.tsx` exporting `default ComponentType<DeskSlotProps>`).
2. Implement `v<N+1>` inside `v<N+1>/` with **zero imports from `v1..vN`** and **zero cross-feature imports** (enforced by `.dependency-cruiser.cjs`).
3. **Do NOT touch `FeatureSlot.tsx`, `DeskShell.tsx`, `slotTypes.ts`, or `FlagContext.tsx`:**
   - `FeatureSlot.tsx` auto-discovers `../../features/*/*/index.tsx` via `import.meta.glob`, sorts `v1..vK` numerically, keeps the lowest version on disk as default, and activates the highest `v<K>` matching `?flags=<slice>_v<K>`.
   - `DeskShell.tsx` automatically renders a `SLOT <slice>` switcher pill whenever `> 1` version exists on disk, and adds a nav tab for any brand-new `<slice>`.
4. Verify in Playwright using `http://127.0.0.1:15173/?flags=<slice>_v<N+1>`.

## 2. Backend Slice (`backend/src/main/java/com/wireapproval/features/<slice>/v<N+1>/`) — Zero Platform Edits
1. Copy `features/<slice>/v<N>/` to `features/<slice>/v<N+1>/` and update `.v<N>` package declarations to `.v<N+1>`.
2. Update `@RequestMapping("/api/v<N+1>/<slice>")` on the slice controller.
3. **Do NOT touch `com.wireapproval.platform..` or rename slice classes/beans:**
   - `WireApprovalApplication` uses `FullyQualifiedAnnotationBeanNameGenerator`, so identical class names across `v1..vN` never collide.
   - `TransfersSliceConfig` auto-detects its `.v<N+1>` package segment via `VersionedGatewaySelector` and resolves `WireApprovalStateMachine-v<N+1>` via `StepFunctionsArnResolver`.
   - `PlatformConfig` routes `VendorDirectoryGateway` to the highest `vendors.v<K>` implementation automatically.
4. Mirror tests under `backend/src/test/java/com/wireapproval/features/<slice>/v<N+1>/`.

## 3. Infrastructure Module (`infra/modules/<slice>/v<N+1>/`) — Zero Platform Edits
1. Copy `infra/modules/<slice>/v<N>/` to `infra/modules/<slice>/v<N+1>/`.
2. **Required:** Append `module "<slice>_v<N+1>"` in `infra/main.tf` with `version_tag = "v<N+1>"` and `name_suffix = "-v<N+1>"`. Auto-discovery does **not** exist for Terraform modules — forgetting this block leaves the new ASL/Lambda unpublished.
3. **Do NOT touch `dynamodb.tf`, `s3.tf`, `archiver.tf`, or `api_gateway.tf`**—`api_gateway.tf` already scopes IAM and `STATE_MACHINE_ARN_PREFIX` across `WireApprovalStateMachine*`.
4. Confirm `./scripts/verify-feature <slice>/v<N+1>` includes a Terraform validate of the new module path.

## 4. Document & Verify
1. Update `FEATURE_MAP.md` with the new `v<N+1>` slice version and flag name (`<slice>_v<N+1>`).
2. Run `./scripts/verify-feature <slice>/v<N+1>`, `./scripts/verify`, and `./scripts/verify-ui`.
