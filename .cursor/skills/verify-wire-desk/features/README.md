# Wire Desk verification map

Maintained source for proving operator-facing Wire Desk behavior. Read this index before driving the app, then open the matching feature file.

## Baseline preconditions

- Prefer `./scripts/verify-ui` (local Spring profile + Vite + Playwright). Defaults: API `18080`, web `15173`.
- Health must report `"profile":"local"`. Do not use an AWS-backed Vite instance for workflow proof.
- Vendors are seeded by the desk/API on first use (`Acme Capital LP`, etc.).
- Never drive an instance you did not start for this verification run when ports conflict (`5173` may already be AWS-pointed).

## Driving conventions

- Start from Submit as Alice unless a feature file says otherwise.
- Prefer ARIA roles and accessible names (`getByRole`) over CSS position.
- Switch personas with the header radio group before signing gates.
- Queue has two versions: default `v1` at `/`, triage `v2` at `/?flags=queue_v2` (header `SLOT queue` cycles versions when both exist on disk).

## Proof and skip reporting

- Capture the user action and resulting state (status stamp + hash-chain badge when releasing).
- UI proof includes screenshots under `.artifacts/ui-<epoch>/`.
- Mutation proof: submit creates a transfer id; approve moves status to `APPROVED_FOR_RELEASE` with `SHA-256 HASH CHAIN VERIFIED`.
- Record which feature file and entry point were used. Do not call a path verified if a different path was driven.

## Features

- [Submit a wire](./submit.md) — idempotent submission as Alice.
- [Transfer queue](./queue.md) — triage desk (default `queue/v2`) + inline quick-sign.
- [Wire dossier](./dossier.md) — authorization slip, gate decision, hash-chain verification.
- [Dual-path & callback](./dual-approval.md) — `$150k` Bob → Dave → Eve release.
- [SoD denial](./sod-denial.md) — submitter cannot self-approve.
- [Reject a gate](./reject.md) — eligible approver rejects to `REJECTED`.
- [Audit export](./audit-export.md) — local archiver / Object Lock proof path.

## Scenario CLI

```bash
./scripts/verify-ui --scenario happy    # default single-path release
./scripts/verify-ui --scenario dual
./scripts/verify-ui --scenario sod
./scripts/verify-ui --scenario reject
./scripts/verify-ui --scenario all
```
