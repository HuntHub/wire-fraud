# Story: Role-aware desk navigation (capability-gated chrome)

Status: **implemented** — capability map in `platform/rbac/deskCapabilities.ts`; `DeskShell` filters nav + role default home.

## Problem

Hosted desk actors are real RBAC (`role_*` groups). Backend already denies out-of-role mutations (submit, gate SoD, vendor CRUD). The shell still shows every tab to every role, so Bob (callback) sees Submit as noise he cannot use.

## Industry pattern (locked)

1. **Capabilities, not scattered role checks** — map `Role` → desk capabilities once; nav and landing ask “can X?”, not `role === SUBMITTER` in five places.
2. **UI is progressive disclosure only** — hide unauthorized chrome; never treat frontend as security. API keeps rejecting.
3. **Least privilege in chrome** — prefer **hide** over disabled-with-tease for primary nav (industry default for maker-checker desks).
4. **Safe view recovery** — if the active view is not allowed for the current actor (persona switch / session lock), land on that role’s default home.
5. **Read vs mutate** — queue/dossier stay visible to gate-working roles (and submitters for their own wires’ transparency); mutate-only surfaces (submit, vendor admin) are capability-gated. In-page `RequireRole` / `gateBlockReason` stay for actions.

Out of scope: external policy engines (Cerbos/Oso), per-permission JWT scopes beyond `role_*`, hiding individual queue cards by ownership.

## Capability matrix (FEATURE_MAP defaults)

| Capability / feature | SUBMITTER | CALLBACK_OFFICER | FINANCE_MANAGER | CONTROLLER | VP_FINANCE |
| --- | --- | --- | --- | --- | --- |
| `submit` | ✓ | | | | |
| `queue` | ✓ | ✓ | ✓ | ✓ | ✓ |
| `dossier` | ✓ | ✓ | ✓ | ✓ | ✓ |
| `vendors` | | | ✓ | ✓ | |

Default home: `submit` for SUBMITTER; `queue` for everyone else.

Rationale: submitters still need Queue/Dossier to track wires they originated; finance/callback never need Submit; vendor master is finance admin (matches existing `RequireRole` + API).

## Implementation (minimal, platform RBAC)

| Area | Change |
| --- | --- |
| `frontend/src/platform/rbac/` | Add pure `deskCapabilities.ts`: `canAccessFeature(role, feature)`, `defaultFeatureForRole(role)`, feature→capability table. Unit-test the matrix. |
| `RequireRole.tsx` | Optional: thin wrapper helpers remain; do **not** duplicate matrix there. |
| `DeskShell.tsx` | Filter `navItems` by `canAccessFeature`; on persona/role change, if `!canAccessFeature(persona.role, view)` → `setView(defaultFeatureForRole)`. |
| Unauthorized view | If somehow on a forbidden feature (stale state), render a short “not available for your role” panel instead of the slot — no silent blank. |
| Slice UIs | No dual-version edits; leave submit’s own role toast as defense-in-depth. |

Zero platform churn for feature versions: this is shell/RBAC, not a `vN` clone.

## Acceptance

1. Sign in / select Bob → nav has Queue, Dossier (no Submit, no Vendors); lands on Queue.
2. Alice → Submit + Queue + Dossier; lands on Submit; no Vendors.
3. Carol/Dave → Queue, Dossier, Vendors; no Submit; land on Queue.
4. Local persona radio (non-Cognito) switching Alice→Bob while on Submit moves to Queue without flash of empty submit form as the home.
5. Vendor create/edit still `RequireRole`-gated; API still 401/403 for wrong role.
6. `./scripts/verify-feature` N/A for platform-only; add focused unit tests + `./scripts/verify-ui` happy path still green for Alice submit.

## Handoff

```text
Implement .cursor/stories/role-aware-desk-nav.md as approved.
Capability map in platform/rbac; filter DeskShell nav + default landing; safe recovery when view unauthorized.
Prove with persona/role matrix unit tests + quick UI check Alice vs Bob vs Carol.
```
