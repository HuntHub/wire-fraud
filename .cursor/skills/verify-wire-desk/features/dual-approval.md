# Dual-path & callback approval

High-risk wires ($150k+ or NEW_BENEFICIARY / BANK_DETAILS_CHANGED) require callback then dual parallel approvals.

## Sub-features

- `dual-submit-high-value` submits `$150,000` to Acme as Alice.
- `dual-callback` Bob (`CALLBACK_OFFICER`) signs `CALLBACK / PRIMARY`.
- `dual-parallel` Dave (`CONTROLLER`) and Eve (`VP_FINANCE`) sign `APPROVAL / SLOT_1` and `SLOT_2`.
- `dual-release` ends at `APPROVED_FOR_RELEASE` with verified hash chain.

## How to get to it (user POV)

- Submit a high-value wire from Submit.
- Open Dossier and switch personas for each gate.

## Driving it with verify-ui

Preconditions:

- Local stack healthy.
- Acme vendor seeded.

- Run `./scripts/verify-ui --scenario dual`.
- Proof screenshots: `20-dual-submitted.png` … `23-dual-released.png`.

## Gotchas

- Alice cannot complete callback or approval gates (SoD).
- Parallel slots may appear together; sign with the matching role only.
- `$25k–$100k` known-vendor wires are DUAL_SEQUENTIAL (Carol then Dave), not parallel.
