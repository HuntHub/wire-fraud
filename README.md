# Multi-Party Wire & Payment Approval Engine

Serverless wire desk that stops business-email-compromise fraud. A transfer is scored, optionally paused for a callback to the phone number already on file, then released only after the required human signatures. Every status change is an append-only hash-chained audit event, copied to S3 Object Lock.

The repo layout is `infra/` (Terraform), `backend/`, and `frontend/`.

## What it enforces

- New beneficiary: +40, `NEW_BENEFICIARY`, callback required.
- Routing number or `SHA-256(account number)` differs from the vendor profile: +60, `BANK_DETAILS_CHANGED`, callback required to the stored phone.
- Amount over $100,000: +50, `HIGH_VALUE_OVER_100K`, callback required.
- Amount from $25,000 through $100,000: +25, `MEDIUM_VALUE_25K_100K`.
- Outside Monday–Friday 08:00–18:00 America/New_York: +15, `AFTER_HOURS_SUBMISSION`.
- Score ≥ 50 or a callback is required: Dave (`CONTROLLER`) and Eve (`VP_FINANCE`) in parallel.
- Score ≥ 25: Carol (`FINANCE_MANAGER`), then Dave.
- Otherwise: Carol alone.
- The submitter cannot sign. One person cannot sign two gates on the same wire. The caller role must match the gate.
- Approver rejection and the 24-hour timeout close the wire as `REJECTED` or `EXPIRED`. Any other task failure quarantines it and fails the Step Functions execution.
- `CALLBACK_REQUESTED` and `APPROVAL_REQUESTED` are the audit events for those pauses. The hash chain still uses `SHA256(prev|transferId|eventType|actorId|newStatus|timestamp)`.

There is no VPC, NAT Gateway, RDS, ECS, or provisioned concurrency. DynamoDB is on-demand. The audit bucket is S3 Standard with Object Lock in governance mode for 3 days.

## Prerequisites

- Java 21 and Maven. Homebrew's `openjdk@21` is keg-only, so if `java -version` is not 21, set `JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"`.
- Node.js 22
- Terraform 1.5 or newer
- AWS credentials for the account that should host the stack

## Build the JAR

```bash
cd backend
mvn clean package
```

The tests cover risk scoring, segregation of duties, and hash-chain tamper detection. The shaded jar is `backend/target/wire-approval-engine.jar`.

## Deploy

**Production:** push to `main` → GitHub Actions `Deploy` (OIDC → AWS) runs verify, `./scripts/ship-backend` (immutable JAR release + Terraform), then publishes the desk SPA.

One-time account bootstrap (remote state + first OIDC role apply):

```bash
./scripts/bootstrap-tf-backend
./scripts/ship-backend   # or infra apply after pull-jar-release — creates gha_deploy_role_arn
```

Break-glass local ship uses the same scripts; do not use laptop-only Terraform state. Objects in the audit bucket stay locked for 3 days, so `terraform destroy` can fail until that window passes.

## Run the desk (local API, no Cognito)

```bash
# Terminal A — local Spring (in-memory Step Functions)
JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home" \
  SPRING_PROFILES_ACTIVE=local SERVER_PORT=8080 \
  mvn -f backend/pom.xml spring-boot:run \
  -Dspring-boot.run.main-class=com.wireapproval.platform.runtime.WireApprovalApplication

# Terminal B — Vite against local API (omit Cognito env vars)
cd frontend
cp .env.example .env
# VITE_API_BASE_URL=http://127.0.0.1:8080
npm install
npm run dev -- --port 5174
```

## Hosted desk (CloudFront + Cognito)

After `terraform apply`, publish the SPA:

```bash
.cursor/skills/deploy-wire-approval/scripts/deploy-frontend.sh
```

Open the `desk_url` output. Sign in as `cognito_operator_username` (temporary password from Terraform; change on first login). API routes require a Cognito JWT — anonymous callers cannot start workflows. After login, the persona bar still selects Alice/Carol/… for SoD demos.

## Run the desk against AWS API from localhost

```bash
cd frontend
# VITE_API_BASE_URL=<api_url>
# VITE_COGNITO_DOMAIN=<cognito_hosted_ui_domain>
# VITE_COGNITO_CLIENT_ID=<cognito_client_id>
# VITE_COGNITO_REDIRECT_URI=http://127.0.0.1:5173/
npm run dev
```

Open http://localhost:5173. The desk seeds three vendors on load:

| Vendor | Id | Routing | Account | Callback |
| --- | --- | --- | --- | --- |
| Acme Capital LP | `acme-capital` | `021000021` | `1002003001` | +1-212-555-0140, Jordan Hale |
| Northstar Fund Admin | `northstar-fund` | `026009593` | `2003004002` | +1-312-555-0177, Priya Shah |
| Summit Legal Partners | `summit-legal` | `121000358` | `3004005003` | +1-415-555-0190, Elena Vasquez |

Re-seed with:

```bash
curl -X POST "$API/api/v2/vendors/seed" \
  -H "x-user-id: alice" \
  -H "x-user-role: SUBMITTER"
```

## Demo

Switch the operator with the MICR bar. These three amounts stay on the same approval tier on a weeknight or a weekend, because after-hours is only +15.

1. **Single signature.** As Alice, submit $10,000 to Acme with the prefilled account. Carol approves `APPROVAL / SLOT_1`. The dossier badge reads `SHA-256 HASH CHAIN VERIFIED`.
2. **Sequential.** Alice submits $40,000 to Acme, unchanged. Carol signs first, then Dave. Eve's button stays disabled.
3. **Callback plus parallel.** Alice submits $150,000 to Acme, or $10,000 with a changed account, or a new unlisted vendor. Bob calls the number on the slip and marks the callback verified. Dave and Eve both sign. Alice cannot sign her own wire.
4. **Duplicate submit.** Submit once, then use `Test duplicate submit`. The same wire id comes back and a second execution is not started.
5. **Rejection.** Reject a gate. The wire becomes `REJECTED`, sibling gates are `VOIDED`, and the execution succeeds as a closed business outcome. A worker crash instead lands on `QUARANTINED` and a failed execution named `ExecutionQuarantined`.

API identity is the `X-User-Id` and `X-User-Role` headers. `RequestIdentityResolver` is the only place that reads them, so a later Cognito authorizer replaces that class and nothing else.

```bash
curl -X POST "$API/api/v2/transfers" \
  -H "content-type: application/json" \
  -H "idempotency-key: $(uuidgen)" \
  -H "x-user-id: alice" \
  -H "x-user-role: SUBMITTER" \
  -d '{"vendorId":"acme-capital","vendorName":"Acme Capital LP","amount":"10000.00","currency":"USD","routingNumber":"021000021","accountNumber":"1002003001"}'
```

Task tokens never appear in API responses. Audit objects land at `audit/year=YYYY/month=MM/day=DD/transferId=<id>/<sk>.json` and stay locked for 3 days, which keeps a test bucket deletable after the retention window.
