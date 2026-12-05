# Frontend Rules (`frontend/`)

## Three-Tier Module Topology (Enforced by `.dependency-cruiser.cjs` & `eslint.config.mjs`)
Every file under `src/` (except `src/main.tsx` and `src/vite-env.d.ts`) must reside in one of three tiers:
1. `src/shared/` (`domain/types.ts`, `domain/eligibility.ts`, `ui/*`):
   - Pure TypeScript domain contracts, deterministic SoD/formatting helpers (`gateBlockReason`, `money`, `roleLabel`, `shortHash`), and stateless UI primitives (`StatusStamp`, `FormField`, `DetailItem`).
   - Zero imports from `src/platform/` or `src/features/`.
2. `src/platform/` (`api/httpClient.ts`, `auth/PersonaContext.tsx`, `rbac/RequireRole.tsx`, `flags/FlagContext.tsx`, `shell/*`):
   - Typed HTTP client injecting `x-user-id`, `x-user-role`, and `idempotency-key`; persona & RBAC context; generic N-version flag evaluation (`?flags=<slice>_v<N>` + `VITE_FEATURE_FLAGS`); and auto-discovering `FeatureSlot` (`import.meta.glob("../../features/*/*/index.tsx")`).
   - **Zero-Churn Platform Rule:** Adding a new feature (`features/<new>/v1`) or evolving/retiring versions (`v2`, `v3..vN`, GC of `v1`) must NOT modify `src/platform/`. Only `src/platform/shell/FeatureSlot.tsx` may dynamically load `src/features/`.
3. `src/features/<slice>/v<N>/` (`submit/v2`, `queue/v2`, `dossier/v2`, `vendors/v1`):
   - Self-contained versioned vertical slices (`index.tsx` default export, `api.ts`, `components/*`).
   - Zero cross-feature imports and zero cross-version imports (`v1 <-> v2 <-> v3`).
   - Never call raw `fetch`—use `platform/api/httpClient.ts` inside slice `api.ts` modules paired with `@tanstack/react-query` (`useQuery`, `useMutation`).

## Strict Static Rules
- `useEffect`, `setTimeout`, `setInterval`, `requestAnimationFrame`, and inline `useFeatureFlag` calls are banned in `src/features/**` and `src/shared/**`.
- `eslint-disable`, `@ts-ignore`, `@ts-expect-error`, and `TODO`/`FIXME`/`HACK` comments are banned across `src/**`.
- UI role gating (`RequireRole`, `gateBlockReason`) is operator UX guidance only; backend `SegregationOfDuties` + `RequestIdentityResolver` remain authoritative.
