# Audit export (local Object Lock stand-in)

After wires move through gates, audit events must remain tamper-evident. Local profile exposes `/api/local/audit-archive` as a stand-in for S3 Object Lock archive listings.

## Sub-features

- `audit-list` returns entries with `hashChainValid` and `immutable`.
- `audit-after-release` includes a released transfer with valid chain.

## How to get to it (user POV)

- Complete a release journey, then call the local archive endpoint (agents) or read doctor output.

## Driving it with verify-ui / curl

Preconditions:

- Local API healthy (`profile=local`).

```bash
./scripts/verify-ui --scenario happy
curl -sf "http://127.0.0.1:${API_PORT:-18080}/api/local/audit-archive" | tee .artifacts/audit-archive.json
```

Proof: JSON contains at least one entry with `"hashChainValid": true` and `"immutable": true`. No `taskToken` keys.

## Gotchas

- Endpoint is `@Profile("local")` only — AWS uses DynamoDB streams → S3 Object Lock via the archiver Lambda.
- Empty archive before any transfers is valid; release a wire first for a positive proof.
