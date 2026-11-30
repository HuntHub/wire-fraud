# Segregation of Duties denial

The wire submitter can never approve or verify any gate on their own wire. One actor can never resolve two gates on the same wire.

## Sub-features

- `sod-self-approve` Alice attempts `APPROVAL / SLOT_1` on her submission and is denied.
- `sod-role-mismatch` wrong role for a gate surfaces an alert / disabled control.

## How to get to it (user POV)

- Submit as Alice, open Dossier, stay as Alice, attempt Sign this gate.

## Driving it with verify-ui

Preconditions:

- Pending SINGLE wire owned by Alice.

- Run `./scripts/verify-ui --scenario sod`.
- Proof: `10-sod-denied.png` shows alert or ineligibility, status not released.

## Gotchas

- UI may hide Sign for ineligible personas; that is a valid denial proof.
- API returns HTTP 403 — PreferRole / SoD message in alert.
