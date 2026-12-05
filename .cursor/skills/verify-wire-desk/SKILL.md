---
name: verify-wire-desk
description: Launch the local Wire Desk (@Profile("local") API + Vite) or drive the live CloudFront desk, capture Playwright proof under .artifacts/. Use when proving UI or HTTP/workflow behavior, after feature-slice changes, or before claiming a wire approval path works.
---

# Verify Wire Desk

Empirical proof for the Multi-Party Wire & Payment Approval Engine. Prefer this skill over hand-waving screenshots or unit tests alone when the user-visible desk or `/api/v1/*` workflow changes.

## Local vs live (two lanes)

| Lane | Command | Touches |
| --- | --- | --- |
| **Local proof** | `./scripts/verify-ui` | In-memory repo + `LocalStepFunctionsGateway` only. No Cognito, Dynamo, or AWS SFN. |
| **Live drive** | `./scripts/drive-live-desk` | Cognito + CloudFront + real API/Dynamo/Step Functions. Populates live tables. |

Never point local Vite at the AWS API for “proof.” Never run live drive without `WIRE_DESK_LIVE=1` and `--yes`.

### Live drive

```bash
WIRE_DESK_LIVE=1 \
LIVE_DESK_USER=desk-operator \
LIVE_DESK_PASSWORD='…' \
  ./scripts/drive-live-desk --yes \
  --scenario dual \
  --tenant harbor \
  --amount 10000000.00
```

Resolves `desk_url` from `terraform output` (or `--desk-url` / `LIVE_DESK_URL`). Writes `.artifacts/live-<epoch>-…/` including `run.json` (`transferId`, tenant, `GSI1PK`, final status). Scenarios: `dual` (default), `happy`, `reject`.

## Launch (local)

From the repo root:

```bash
./scripts/verify-ui
./scripts/verify-ui --scenario dual|sod|reject|all
./scripts/doctor
```

`./scripts/verify-ui` (default `--scenario happy`):
1. Resolves Java 21 (Homebrew `openjdk@21` when needed).
2. Starts Spring Boot with `SPRING_PROFILES_ACTIVE=local` on `API_PORT` (default `18080`), main class `com.wireapproval.platform.runtime.WireApprovalApplication`.
3. Starts Vite on `WEB_PORT` (default `15173`) with `VITE_API_BASE_URL=http://127.0.0.1:$API_PORT`.
4. Waits until `GET /health` and the Vite root both succeed.
5. Runs headless Chromium (Playwright) against the desk, then tears down both processes on exit.

Ready means: `curl -sf http://127.0.0.1:$API_PORT/health` returns JSON with `"profile":"local"`, and the desk HTML loads on the Vite port.

For interactive exploration (not the scripted proof), use disposable ports:

```bash
# API
JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home" \
  SPRING_PROFILES_ACTIVE=local SERVER_PORT=8080 \
  mvn -B -f backend/pom.xml spring-boot:run \
  -Dspring-boot.run.main-class=com.wireapproval.platform.runtime.WireApprovalApplication

# Desk (separate terminal)
cd frontend && VITE_API_BASE_URL=http://127.0.0.1:8080 npx vite --host 127.0.0.1 --port 5174 --strictPort
```

Do not drive a Vite instance pointed at AWS for local workflow proof — use `@Profile("local")` so Step Functions simulation and in-memory storage stay deterministic.

## Doctor

```bash
curl -sf "http://127.0.0.1:${API_PORT:-18080}/health"
curl -sf -o /dev/null -w "%{http_code}\n" "http://127.0.0.1:${WEB_PORT:-15173}/"
lsof -iTCP:"${API_PORT:-18080}" -iTCP:"${WEB_PORT:-15173}" -sTCP:LISTEN
```

Require health JSON with `"status":"ok"` and `"profile":"local"`, HTTP 200 from Vite, and listeners owned by the processes this run started. If Vite is already on `5173` for AWS, use `5174`/`8080` for local proof instead of hijacking the shared instance.

## Drive

1. Read `.cursor/skills/verify-wire-desk/features/README.md`, then the feature file for the path under test.
2. Prefer `./scripts/verify-ui` for the canonical Submit → Queue v1/v2 → Dossier release journey (it already encodes stable ARIA names and persona radios).
3. For a single slice static gate without booting the desk: `./scripts/verify-feature <slice>/v<N>` (e.g. `queue/v2`, `transfers/v1`).
4. Full deterministic gate: `./scripts/verify`.

Stable UI handles (from the desk):
- Persona radios: accessible name matching `/alice.*SUBMITTER/i`, `/carol.*FINANCE_MANAGER/i`, etc.
- Nav: buttons named `Submit`, `Queue`, `Dossier` (exact).
- Submit: `#vendor`, `#amount`, button `Submit wire`, text `Wire accepted`.
- Queue v1: `#status-filter`.
- Queue v2 (`/?flags=queue_v2`): text `Open Wire Exposure`, tabs `Needs My Signature` / `Closed / Released`, button `/Quick-sign APPROVAL SLOT_1/i`, button `Approve gate`.
- Dossier: text `APPROVED FOR RELEASE`, `SHA-256 HASH CHAIN VERIFIED`.

## Evidence

- Scripted run writes under `.artifacts/ui-<epoch>/` (e.g. `01-submitted.png`, `02-queue-v1.png`, `03-queue-v2-triage.png`, `04-dossier-released.png`, plus `api.log` / `web.log`).
- Proof standards: exercise the real operator path (persona switch + gate decision); capture both the action screen and the resulting status/hash-chain badge; responses must never contain `taskToken`.
- Keep `.artifacts/` for the report — cleanup must not delete proof.

## Cleanup

`./scripts/verify-ui` traps `EXIT` and kills only the `API_PID` / `WEB_PID` it started. For manual stacks, kill those PIDs explicitly. Never `pkill -f vite` / `pkill -f spring-boot` by name (may kill the user's AWS-backed desk).

## Helpers

| Command | Purpose |
| --- | --- |
| `./scripts/verify-ui` | Launch **local** stack + Playwright operator journey (no AWS) |
| `./scripts/probe-policy-packs` | Local Harbor vs Northstar pack divergence (API `/api/v2` + `?flags=submit_v2` UI) |
| `./scripts/drive-live-desk` | Playwright against **live** desk (gated; writes real Dynamo/SFN) |
| `./scripts/verify` | Frontend lint/types/depcruise + backend tests + Terraform validate |
| `./scripts/verify-feature <slice>/v<N>` | Slice-scoped static/isolation gate |

Feature recipes live in `.cursor/skills/verify-wire-desk/features/`.
