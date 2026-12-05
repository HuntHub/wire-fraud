---
name: hunt-ui-spacing
description: Find Wire Desk visual spacing bugs—state-driven layout shift (CLS) and sibling rhythm gaps. Use when hunting UI polish issues, layout jumps on persona/form/gate state changes, or after the user says spacing looks wrong despite prior CLS fixes.
---

# Hunt UI spacing bugs

Two different bugs. **CLS-only Playwright diffs miss rhythm bugs.** Run both passes before claiming the desk spacing is clean.

## Why the legal-name miss happened

| Pass | What it measures | Catches | Misses |
| --- | --- | --- | --- |
| **A — state CLS** | Same node’s `width`/`height`/`x`/`y` across persona, vendor, edit, pending, gate-type | Reserved-slot failures, label min-width, wrap jumps | Uneven gaps between siblings that never change with state |
| **B — sibling rhythm** | Gap (`next.top − prev.bottom`) along a form/toolbar/card stack | Missing `mt-*` / `gap-*`, flush fields, one control tighter than its neighbors | — |

Legal name was always flush to `#vendor` (`gap = 0`) while the amount grid used `16px`. Pass A stayed green after “always show legal name”; Pass B is what surfaced it.

## When to use

- User asks to polish UI, find visual bugs, or “spacing despite state changes”
- Prior invisible/`min-w` / reserved-slot fixes were “good catch but not it”
- Submit/queue/dossier/vendors forms or chip rows changed

Launch the local desk the same way as `verify-wire-desk` (disposable ports, `@Profile("local")`). Prefer 390 and 1280 viewports.

## Pass A — state CLS

For each interaction that changes React/UI state without navigating away:

1. Snapshot `getBoundingClientRect()` for chrome that should stay put (nav, stamps, primary buttons, reserved warning rows, aside height).
2. Flip state (persona, tenant, known↔new vendor, create↔edit, Quick-sign expand, pending label, gate type).
3. Diff. Flag any `|Δw|`, `|Δh|`, `|Δx|`, `|Δy|` > 1px on nodes that are not intentional new content (modals, result panels, expanded editors).

**Typical fixes:** `invisible` ghost with the *longest* copy (not the short happy-path string), `min-w-[…]` for label swaps, `min-h` for wrap-prone chip rows, always-on `ring-1` / `border` so selection does not add pixels.

**Do not stop here** if the user hinted at spacing and Pass A is clean.

## Pass B — sibling rhythm (required)

Walk **direct children** (or labeled field groups) of each primary surface: submit `<form>`, vendors `<form>`, triage toolbar, queue card header/chip row, dossier slip sections.

```js
const gap = (a, b) => b.getBoundingClientRect().top - a.getBoundingClientRect().bottom;
// expect sibling gaps in a stack to match the local rhythm (usually 12–16px on this desk)
```

Flag:

- `gap === 0` (or ≪ neighbors) between controls that are not a label/input pair
- One field group with different top margin than its siblings after a state-conditional was “always shown”
- Chip/flag rows mixing `rounded-full` + `text-[11px]` next to `rounded-sm` + `text-xs`
- Primary actions whose width changes with gate/persona copy (`Verify by phone` vs `Sign this gate`)

Helper (optional): from repo root, with desk already up,

```bash
WEB_PORT=15203 node .cursor/skills/hunt-ui-spacing/measure-rhythm.mjs
```

## Pass C — intentional growth (document, don’t “fix” blindly)

These *should* change height; do not paper over with huge invisible shells unless the user wants stable chrome around them:

- Submission result panel, Quick-sign expand body, gate decision modal callback block, vendors RequireRole create form, skeleton → data

## Desk checklist (short)

1. Submit: `#vendor` → legal name → amount grid gaps equal; bank/error ghosts use longest copy; flag row `min-h` for two chip lines.
2. Vendors: create↔edit title/actions; list Edit/Deactivate height by role.
3. Queue: stamp width stable; Quick-sign/Hide sign-off `min-w`; chip radius/type match; Alice↔Carol gate row height.
4. Dossier: Sign/Verify `min-w`; hash badge width; slip action `min-h`.
5. Shell: nav/lane tabs always `ring-1`; persona tiles equal height.

## Evidence

Write rect dumps or screenshots under `.artifacts/ui-spacing-<epoch>/`. Report which pass found the bug (A vs B). If only A was run and the user says “still not it,” run B immediately—do not add another reserved slot by habit.
