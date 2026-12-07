# Feature & Architecture Map

Deferred production hardening (invites, IdP, tenancy, audit retention, etc.): [`.cursor/GOLD_STANDARD_UPGRADES.md`](.cursor/GOLD_STANDARD_UPGRADES.md).

## Versioned Feature Slice Matrix

| Slice | Active Version | Frontend (`frontend/src/features/`) | Backend (`com.wireapproval.features.`) | Infrastructure (`infra/modules/`) | Flag (`?flags=`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Submit Wire** | `v2` | `submit/v2/` (live risk preview) | Uses `transfers.v2` + `vendors.v2` | Uses `transfers/v2` + `vendors/v2` | — |
| **Transfer Queue** | `v2` | `queue/v2/` (`QueueFeatureV2`) | Uses `transfers.v2` | Uses `transfers/v2` | — |
| **Wire Dossier** | `v2` | `dossier/v2/` (gate timeline first) | Uses `transfers.v2` | Uses `transfers/v2` | — |
| **Vendor Directory UI** | `v2` | `vendors/v2/` | `vendors.v2` API (seed/list/create/update/deactivate) | `vendors/v2` routes | — |
| **Transfers Engine** | `v2` | Consumed via `/api/v2/transfers*` | `transfers/v2/` (`TenantPolicyPacks` / `RiskPolicy`, 24h waits) | `transfers/v2/` | `STATE_MACHINE_ARN_V2` / prefix |
| **Vendor Directory API** | `v2` | — | `vendors/v2/` (+ Harbor Custody seed; soft-deactivate) | `vendors/v2/` | `/api/v2/vendors*` |
| **Invites** | `v1` | `?invite=` redeem in platform auth (`App` / `cognitoSession`) | `invites/v1/` (`POST /api/v2/invites/redeem`) | `api_gateway` route + HMAC secret + Cognito group IAM | — |

## Shared & Platform Foundations
- **Frontend Shared (`frontend/src/shared/`):** `domain/types.ts`, `domain/eligibility.ts`, `ui/{StatusStamp,FormField,DetailItem,Skeleton}.tsx`.
- **Frontend Platform (`frontend/src/platform/`):** `api/httpClient.ts`, `auth/{PersonaContext,TenantContext,CognitoAuthContext,cognitoSession}`, `rbac/RequireRole.tsx`, `flags/FlagContext.tsx`, `shell/{DeskShell,FeatureSlot,App}.tsx`.
- **Multi-tenant desk:** Desk callers send `X-Tenant-Id` (`northstar` / `harbor`). Cognito JWT tenants from `tenant_<id>` groups (selection only); actor id + role from the token (`role_<ROLE>` groups) — persona headers are ignored under Cognito. Local keeps the persona switcher + required `X-Tenant-Id`.
- **Signed invites:** Ops mints `./scripts/mint-desk-invite --tenant harbor --role CONTROLLER --email …`; link encodes tenant+role+email (HMAC). Redeem requires matching Cognito/Google email, then `AdminAddUserToGroup` (`tenant_*` + `role_*`) → token refresh.
- **Google SSO (optional):** Cognito IdP `Google` via SSM-backed credentials (`./scripts/seed-google-sso-ssm`). Pre Token Generation is a no-op; role/tenant come from invite redeem. Desk shows Continue with Google when `VITE_GOOGLE_SSO=true`.
- **Policy packs (transfers/v2):** `TenantPolicyPacks` — Northstar medium ≥$20k / high >$100k; Harbor medium ≥$10k / high >$50k. Scoring uses `findTenantId`; submit preview mirrors packs.
- **Tenant vendor master (vendors/v2):** Dynamo/InMemory PK `TENANT#{tenantId}#VENDOR#{vendorId}`; seeds partitioned (northstar: acme/northstar-fund/summit; harbor: harbor-custody). Cross-tenant `vendorId` resolves empty → `NEW_BENEFICIARY` scoring path.
- **Backend Shared (`com.wireapproval.shared`):** `domain/*` records/enums, `crypto/{AccountFingerprint,HashChainService,Timestamps}`, `error/*`.
- **Backend Platform (`com.wireapproval.platform`):** `runtime/{WireApprovalApplication,StreamLambdaHandler}`, `identity/{RequestIdentityResolver,TenantScope,BearerIdentityClaimsParser,CognitoJwtClaimsParser}`, `web/{TenantScopeFilter,ApiExceptionHandler,LocalHealthController,LocalAuditArchiveController}`, `persistence/{WireApprovalRepository,DynamoWireApprovalRepository,InMemoryWireApprovalRepository,TenantIsolation}`, `integrations/{StepFunctionsGateway,AwsStepFunctionsGateway,VendorDirectoryGateway,VersionedGatewaySelector,StepFunctionsArnResolver}`, `archiver/AuditStreamArchiverHandler`, `config/PlatformConfig`.
- **Infra Platform (`infra/*.tf`):** `dynamodb.tf`, `s3.tf`, `artifacts.tf` (immutable JAR releases), `frontend_hosting.tf` (S3+CloudFront desk), `cognito.tf` (User Pool + JWT authorizer), `archiver.tf`, `api_gateway.tf` (`STATE_MACHINE_ARN_PREFIX*`), `cloudwatch_dashboard.tf` (ops dashboard), `moved.tf`.
- **Backend releases:** CI `Deploy` on `main` (OIDC) runs `./scripts/ship-backend` → `releases/<git-sha>/wire-approval-engine.jar` + pin; infra-only uses `./scripts/pull-jar-release`. Remote Terraform state required. Slice versioning (`transfers/vN`) stays the workflow lever.

- **Ops dashboard:** CloudWatch `wire-approval-desk` — API Gateway, API/worker Lambdas, Step Functions, DynamoDB, CloudFront (terraform output `ops_dashboard_url`).


## Delivery: in-place vs new lane
- **Compatible changes** (additive API/UI, bugfixes, RBAC tightening, tenant allow-list from identity) edit the **current** FEATURE_MAP baseline for that slice in place. Do not dual-sync versions.
- **Breaking workflow changes** (ASL shape, wait semantics, gate topology that would strand in-flight executions) open a **new transfers lane** (`transfers/v(N+1)` via `new-feature-version`) and keep the old module until RUNNING count is zero, then GC.

## Backend HTTP Endpoints
- `POST /api/v2/vendors/seed`, `GET /api/v2/vendors`, `POST /api/v2/vendors`, `PUT /api/v2/vendors/{vendorId}`, `DELETE /api/v2/vendors/{vendorId}` (deactivate) → `vendors.v2`
- `POST /api/v2/transfers` → `transfers.v2` (policy-as-data; ASL wait 86400s)
- `GET /api/v2/transfers`, `GET …/{id}`, `POST …/gates/{gateType}/{slot}/decision`
- `POST /api/v2/invites/redeem` → `invites.v1` (Bearer Cognito; HMAC invite → Cognito groups)
- `GET /health` → local readiness
- `GET /api/local/audit-archive` → local Object Lock stand-in (`hashChainValid` entries)

## Step Functions Workflow
- `transfers/v2`: callback/approval waits up to 24h (`TimeoutSeconds: 86400`)
- Workers under `features.transfers.v2.worker`

## Verification Commands
- `./scripts/verify-feature <slice>/v<N>`
- `./scripts/verify`
- `./scripts/verify-ui [--scenario happy|dual|sod|reject|all]`
- `./scripts/verify-sod-hashchain`
- `./scripts/audit-architecture [base-ref]`
- `./scripts/doctor`
