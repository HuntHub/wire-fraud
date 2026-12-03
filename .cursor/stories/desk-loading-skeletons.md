# Story: Desk loading skeletons (no false empties, no stale persona)

Status: **empirically confirmed** — probe against local desk `http://127.0.0.1:5174` + API `:8080` (`@Profile("local")`), Playwright + 1500ms delay on transfer list GETs. Artifacts: `.artifacts/loading-probe-1796254810/` (`report-r2.json`, screenshots).

## Measured root causes

### A — Lazy chunk (`FeatureSlot` Suspense)

**Confirmed.** Cold open of Queue after `goto` shows main text `Loading desk slice…` before the slice mounts (~first ~100ms in probe; also caught on hard reload → Queue).

| When | Repeats? |
| --- | --- |
| First open of a slice version in the page session | Once per version per full reload |
| Revisit after chunk cached | No |

### B — Pending query rendered as settled empty

**Confirmed.** Queue uses `transfersQuery.data ?? []` and paints full triage chrome immediately.

With list GET delayed 1500ms, while `inFlight`:

- `Open Wire Exposure` chrome present
- `$0.00` / ready count `0`
- copy **`No wires in this triage lane.`**

That is a **false empty**, not a loading state.

| Trigger | Measured |
| --- | --- |
| Cold Queue (no cache) | Suspense → then false empty + zero chrome while request in flight |
| Warm remount same persona (cache hit) | **Acme content immediate**; refetch may be in flight; **no** false empty |
| Persona Alice → Carol (new query key) | Immediate false empty + zeros for Carol; **does not** keep Alice’s Acme list (`keepPreviousData` absent); settles to Carol’s list after GET |

So: flash is **not only initial**. It repeats on every **cold cache miss**, especially **persona switch**. Warm same-key remount is fine.

Note: waiting for visible “Open Wire Exposure” is **not** waiting for data — chrome mounts with zeros while pending.

## Product decision (locked)

Prefer **skeleton / pending UI** over prior-persona `placeholderData`. Wrong-actor wires on a maker-checker desk are worse than a short skeleton.

## Goal

- Chunk wait → shell/slot skeleton (not bare Suspense text).
- Query `isPending` / no cache → layout skeleton; never settled empty or zero KPIs as if loaded.
- Warm cache for **current** query key → show data immediately.
- True empty only after successful fetch with `[]`.

## Scope (FEATURE_MAP defaults only)

| Slice | Edit |
| --- | --- |
| `queue` | **v2** only (default) |
| `dossier` | **v1** only (default; `v2` flagged) |
| `submit` | **v1** only (default; `v2` flagged) |
| `vendors` | **v1** only |
| `shared/ui` | Skeleton primitives OK |
| `platform/shell/FeatureSlot.tsx` | Suspense fallback → shell skeleton |

No dual-version edits. Out of scope: keep-all-tabs mounted, prefetch-on-hover, `staleTime` redesign, Cognito copy, backend latency.

## Acceptance (probe-backed)

1. Cold Queue with delayed list GET: skeleton while in flight; **never** `No wires…` + `$0.00` as settled.
2. Persona switch with delayed GET: skeleton; never prior persona rows; never false empty.
3. Warm remount same persona: cached rows remain visible (already true today — do not regress).
4. After success with `[]`: real empty copy OK.
5. Chunk miss: shell skeleton instead of `Loading desk slice…`.
6. `aria-busy` on pending regions; decorative skeletons `aria-hidden`.

## Proof for implementer

- Extend `./scripts/verify-ui` (or sibling probe) with delayed list GET + assert no `No wires` while request outstanding; persona-switch case; warm remount still shows cached vendor/wire.
- `./scripts/verify-feature` for touched defaults; `./scripts/verify` before PR.

## Open questions

1. Pulse vs static skeleton in `bg-card` / `ring-line` vocabulary?
2. Submit: disable whole form while vendors pending, or skeleton only the vendor control?
3. Include `FeatureSlot` fallback in same PR?

## Handoff prompt (after UX answers)

```text
/poteto-mode implement .cursor/stories/desk-loading-skeletons.md as approved.
Edit FEATURE_MAP default versions only (queue/dossier/submit v2, vendors v1).
Skeletons on pending with no cache; never prior-persona placeholderData.
Prove with delayed-GET UI probe + verify-feature.
```
