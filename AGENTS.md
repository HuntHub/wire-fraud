# Repository Engineering Laws

## Symmetric Feature-Forward Architecture
`wire-fraud` is organized into three isolated deployment stacks (`frontend/`, `backend/`, `infra/`). Every stack follows the same three-tier internal topology:
1. **`shared/`**: Pure, stateless domain types, formatting/SoD display helpers, cryptographic hash-chain math, and UI primitives. Zero framework, HTTP, or cloud SDK dependencies.
2. **`platform/`**: Stable runtime shell, authentication/RBAC (`RequestIdentityResolver`, `PersonaContext`, `RequireRole`), feature-flag slot routing (`FeatureSlot`), persistence ports (`WireApprovalRepository`), integration ports (`StepFunctionsGateway`, `VendorDirectoryGateway`), and stateful cloud singletons (`DynamoDB`, `S3 Object Lock`, `API Gateway`, stream archiver). `platform/` never imports business logic from `features/` (except `FeatureSlot` mounting versioned views on the frontend).
3. **`features/<slice>/v<N>/` (and `infra/modules/<slice>/v<N>/`)**: Self-contained, immutable versioned vertical slices.
   - Cross-feature (`features/<a>` -> `features/<b>`) and cross-version (`v2` -> `v1`) imports are mechanically blocked by ArchUnit (`ArchitectureBoundariesTest`) and `dependency-cruiser` (`.dependency-cruiser.cjs`).
   - Inter-feature data needs on the backend go through narrow ACL ports in `platform/integrations/` (e.g., `VendorDirectoryGateway`).
   - Major behavioral rewrites clone the current baseline into `v(N+1)` via `.agents/skills/new-feature-version/SKILL.md`; ordinary fixes edit only that baseline. Never dual-sync two versions in one change (`./scripts/audit-architecture` fails closed). Retire old versions with `.agents/skills/gc-old-version/SKILL.md`.
   - **Delivery: in-place vs new lane.** Compatible changes (additive HTTP/UI, identity/RBAC, vendor master CRUD) edit the current FEATURE_MAP lane in place. Breaking **transfers workflow** changes (ASL / wait / gate topology that could strand RUNNING executions) open a new `transfers/v(N+1)` lane; keep the prior module until drain, then GC.
   - **Zero-Churn Platform Rule:** Adding `v2..vN`, a brand-new feature, or GCing `v1` must NOT edit `platform/` or `shared/`. Frontend slots auto-discover via `import.meta.glob`; backend uses FQCN bean names + `VersionedGatewaySelector` / `StepFunctionsArnResolver`; infra scopes IAM via `STATE_MACHINE_ARN_PREFIX*`.

## Non-Negotiable Domain & Security Invariants
- **Segregation of Duties (`SegregationOfDuties`):** The wire submitter can never approve or verify any gate on their own wire. One actor can never resolve two gates on the same wire. The caller's `Role` must match the gate's `requiredRole`.
- **Single Caller Identity Boundary:** `com.wireapproval.platform.identity.RequestIdentityResolver` is the ONLY class permitted to read `X-User-Id` and `X-User-Role` headers (and always rejects `Role.SYSTEM`).
- **Task Token Secrecy:** Step Functions `taskToken` values are internal orchestration secrets. They must NEVER appear in `*Response` DTOs, logs, or frontend state.
- **Tamper-Evident Audit Hash Chain:** Every state transition appends an `AuditEvent` linked via `SHA256(prevEventHash|transferId|eventType|actorId|newStatus|timestamp)` from `GENESIS`, verified on read by `HashChainService.verify(...)`.
- **Zero Escape-Hatch Comments:** `eslint-disable`, `@ts-ignore`, `@ts-expect-error`, `@SuppressWarnings`, and `TODO`/`FIXME`/`HACK` comments are banned. Fix the root cause.

## Workflow & Verification
1. Check `FEATURE_MAP.md` before modifying routes, workflow states, or versioned slices.
2. **Local Parity:** Any change to `WireApprovalRepository`, `StepFunctionsGateway`, or `infra/modules/transfers/v<N>/asl.tftpl` must keep `@Profile("local")` (`InMemoryWireApprovalRepository` and `LocalStepFunctionsGateway`) behaviorally aligned with AWS production adapters.
3. **Agent operating system:** Prefer `/poteto-mode` (pstack) for non-trivial delivery. Project rule: `.cursor/rules/agent-delivery.mdc`. Empirical proof skill: `.cursor/skills/verify-wire-desk/SKILL.md`.
4. **Definition of Done:**
   - `./scripts/verify-feature <slice>/v<N>` for fast slice-level iteration.
   - `./scripts/verify` for full-repo static, unit, ArchUnit, `jqwik` property, and Terraform gates.
   - `./scripts/verify-ui` (or follow `verify-wire-desk`) when touching `frontend/` or HTTP/workflow behavior.
   - `./scripts/verify-sod-hashchain` when SoD/hash-chain code changes; `./scripts/audit-architecture` (also via `./scripts/verify`) on PRs — fails if one change edits two versions of the same slice; `./scripts/doctor` before driving a local desk.
