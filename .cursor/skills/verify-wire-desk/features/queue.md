# Transfer queue

Queue lists wires for the active persona. Default on disk is the triage desk (`queue/v2`) with exposure KPIs and inline quick-sign.

## Sub-features

- `queue-exposure` shows Open Wire Exposure / Ready For &lt;persona&gt; KPIs.
- `queue-triage` filters `Needs My Signature` and offers `Quick-sign APPROVAL SLOT_1`.
- `queue-inline-approve` signs a gate without opening Dossier first.

## How to get to it (user POV)

- Choose nav button `Queue`.
- Switch to Carol (or the role matching a pending gate) before signing.

## Driving it with verify-ui / Playwright

Preconditions:

- At least one pending wire exists (submit `$10,000` to Acme first).
- `frontend/src/features/queue/v2/` is present on disk (v1 retired).

- Click `Queue`, wait for `Open Wire Exposure`. Select Carol, tab `Needs My Signature`.
- **Inline sign.** Click `/Quick-sign APPROVAL SLOT_1/i`, fill verification note, click `Approve gate`. Tab `Closed / Released` then `Full dossier`.
- **Proof.** Screenshot `02-queue.png` from `./scripts/verify-ui --scenario happy`.

## Gotchas

- Inline approve still enforces backend SoD — Alice cannot quick-sign her submission.
- New queue major UX ships as `queue/v3` via clone, not by mutating `v2`.
