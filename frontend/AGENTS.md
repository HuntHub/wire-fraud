# Frontend Rules (`frontend/`)

## Three-Tier Module Topology (Enforced by `.dependency-cruiser.cjs` & `eslint.config.mjs`)
Every file under `src/` (except `src/main.tsx`) must reside in one of three tiers:
1. `src/shared/` (`domain/types.ts`, `domain/eligibility.ts`, `ui/*`):
   - Pure TypeScript domain contracts, deterministic SoD/formatting helpers (`gateBlockReason`, `money`, `roleLabel`, `shortHash`), and stateless UI primitives (`StatusStamp`, `FormField`, `DetailItem`).
   - Zero imports from `src/platform/` or `src/features/`.
2. `src/platform/` (`api/httpClient.ts`, `auth/PersonaContext.tsx`, `rbac/RequireRole.tsx`, `flags/FlagContext.tsx`, `shell/*`):
   - Typed HTTP client injecting `x-user-id`, `x-user-role`, and `idempotency-key`; persona & RBAC context; URL/env feature flag evaluation (`?flags=<slice>_v2` + `VITE_FEATURE_FLAGS`); and desk shell layout.
   - Only `src/platform/shell/{App.tsx,FeatureSlot.tsx}` may import feature entry points to mount `v1` vs `v2` slices.
3. `src/features/<slice>/v<N>/` (`submit/v1`, `queue/v1`, `dossier/v1`):
   - Self-contained versioned vertical slices (`index.tsx`, `api.ts`, `components/*`).
   - Zero cross-feature imports and zero cross-version imports.
   - Never call raw `fetch`—use `platform/api/httpClient.ts` inside slice `api.ts` modules paired with `@tanstack/react-query` (`useQuery`, `useMutation`).

## Strict Static Rules
- `useEffect`, `setTimeout`, `setInterval`, `requestAnimationFrame`, and inline `useFeatureFlag` calls are banned in `src/features/**` and `src/shared/**`. Use TanStack Query options (`refetchInterval`, `enabled`, `invalidateQueries`), event handlers, or `<FeatureSlot>`.
- `eslint-disable`, `@ts-ignore`, `@ts-expect-error`, and `TODO`/`FIXME`/`HACK` comments are banned across `src/**`.
- UI role gating (`RequireRole`, `gateBlockReason`) is operator UX guidance only; backend `SegregationOfDuties` + `RequestIdentityResolver` remain authoritative.
