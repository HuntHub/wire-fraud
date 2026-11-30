# Submit a wire

Submit lets Alice (SUBMITTER) create an idempotent wire to a seeded vendor and open the resulting dossier.

## Sub-features

- `submit-known-vendor` submits `$10,000` to Acme with prefilled routing/account.
- `submit-accepted` shows `Wire accepted` and a transfer id.
- `submit-open-dossier` navigates from the acceptance card into Dossier.

## How to get to it (user POV)

- Open the desk root (Submit tab is default).
- Choose persona `alice :: SUBMITTER` if another persona is selected.
- Fill amount and choose `Submit wire`.

## Driving it with verify-ui / Playwright

Preconditions:

- Local stack healthy (`./scripts/verify-ui` or manual local API + Vite).
- Vendor option `Acme Capital LP` is present in `#vendor`.

- **Select vendor & amount.** Ensure `#vendor` includes Acme; fill `#amount` with `10000.00`.
- **Submit.** Click button `Submit wire`. Text `Wire accepted` appears with a transfer id.
- **Proof.** Screenshot the acceptance card (scripted: `.artifacts/ui-*/01-submitted.png`). Optionally click `Open the dossier`.

## Gotchas

- Only `SUBMITTER` may create wires; other personas get API 403.
- Duplicate submit with the same idempotency key must return the same transfer id (desk has `Test duplicate submit`).
- After-hours submissions add risk flag `AFTER_HOURS_SUBMISSION` (+15) — still SINGLE tier for `$10,000` to a known vendor.
