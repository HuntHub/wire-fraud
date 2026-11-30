# Reject a gate

An eligible approver can reject a pending gate; the wire moves to `REJECTED` and sibling gates void.

## Sub-features

- `reject-single` Carol rejects `APPROVAL / SLOT_1` on a `$10k` Acme wire.
- `reject-status` Dossier shows `REJECTED` and hash chain remains valid.

## How to get to it (user POV)

- Open Dossier for a pending wire, switch to the required role, choose Reject in the gate modal.

## Driving it with verify-ui

- Run `./scripts/verify-ui --scenario reject`.
- Proof: `30-rejected.png`.

## Gotchas

- Reject still appends an audit event; chain must stay valid.
- Do not treat timeout/expire as the same path as explicit reject.
