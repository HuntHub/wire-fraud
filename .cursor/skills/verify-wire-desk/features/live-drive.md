# Live desk drive

Populate real Cognito-backed desk / Dynamo / Step Functions with a scripted operator path.

## Sub-features

- `live-dual` — high-value wire → Bob callback → Dave + Eve → `APPROVED_FOR_RELEASE`
- `live-happy` — low-value Carol quick-sign path on live queue
- `live-reject` — Carol rejects from dossier

## How to run

```bash
WIRE_DESK_LIVE=1 LIVE_DESK_USER=desk-operator LIVE_DESK_PASSWORD='…' \
  ./scripts/drive-live-desk --yes --scenario dual --tenant harbor
```

## Gotchas

- Requires `WIRE_DESK_LIVE=1` and `--yes`; credentials via env only.
- SnapStart / SFN gates need longer waits than local (script uses up to 90s).
- Follow-up in AWS: `run.json` → `transferId` + `GSI1PK=TENANT#{tenant}#TRANSFERS`.
- Local regression stays on `./scripts/verify-ui` — do not merge the lanes.
