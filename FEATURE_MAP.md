# Feature & Architecture Map

## Versioned Feature Slice Matrix

| Slice | Active Version | Frontend (`frontend/src/features/`) | Backend (`com.wireapproval.features.`) | Infrastructure (`infra/modules/`) | Flag (`?flags=`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Submit Wire** | `v2` (default; `v1` retired) | `submit/v2/` (live risk preview) | Uses `transfers.v2` + `vendors.v2` | Uses `transfers/v2` + `vendors/v2` | — |
| **Transfer Queue** | `v2` (default; `v1` retired) | `queue/v2/` (`QueueFeatureV2`) | Uses `transfers.v2` | Uses `transfers/v2` | — |
| **Wire Dossier** | `v1` (default), `v2` (flagged) | `dossier/v1/`, `dossier/v2/` (gate timeline first) | Uses `transfers.v2` (default UI) | Uses `transfers/v2` | `dossier_v2` |
| **Vendor Directory UI** | `v1` | `vendors/v1/` | `vendors/v2` API (seed/list) | `vendors/v2` routes | — |
| **Transfers Engine** | `v1` (default API), `v2` (side-by-side) | Consumed via `/api/v1/transfers*` (desk) / `/api/v2/transfers*` | `transfers/v1/`, `transfers/v2/` (`TenantPolicyPacks` / `RiskPolicy`, 24h waits) | `transfers/v1/`, `transfers/v2/` | `STATE_MACHINE_ARN_V1` / `V2` |
| **Vendor Directory API** | `v1` + `v2` | — | `vendors/v1/`, `vendors/v2/` (+ Harbor Custody seed) | `vendors/v1/`, `vendors/v2/` | `/api/v1\|v2/vendors*` |

## Shared & Platform Foundations
- **Frontend Shared (`frontend/src/shared/`):** `domain/types.ts`, `domain/eligibility.ts`, `ui/{StatusStamp,FormField,DetailItem,Skeleton}.tsx`.
- **Frontend Platform (`frontend/src/platform/`):** `api/httpClient.ts`, `auth/{PersonaContext,TenantContext,CognitoAuthContext,cognitoSession}`, `rbac/RequireRole.tsx`, `flags/FlagContext.tsx`, `shell/{DeskShell,FeatureSlot,App}.tsx`.
- **Multi-tenant desk (phase 1):** Desk callers send `X-Tenant-Id` (`northstar` = Northstar Capital, `harbor` = Harbor Fund). `transfers/v1` list/get/create/decide are tenant-isolated; workers load by transfer id without tenant scope.
- **Policy packs (transfers/v2):** `TenantPolicyPacks` — Northstar medium ≥$20k / high >$100k; Harbor medium ≥$10k / high >$50k. Scoring uses `findTenantId`; submit preview mirrors packs.
- **Tenant vendor master (vendors/v2):** Dynamo/InMemory PK `TENANT#{tenantId}#VENDOR#{vendorId}`; seeds partitioned (northstar: acme/northstar-fund/summit; harbor: harbor-custody). Cross-tenant `vendorId` resolves empty → `NEW_BENEFICIARY` scoring path.
- **Backend Shared (`com.wireapproval.shared`):** `domain/*` records/enums, `crypto/{AccountFingerprint,HashChainService,Timestamps}`, `error/*`.
- **Backend Platform (`com.wireapproval.platform`):** `runtime/{WireApprovalApplication,StreamLambdaHandler}`, `identity/{RequestIdentityResolver,TenantScope,BearerIdentityClaimsParser,CognitoJwtClaimsParser}`, `web/{TenantScopeFilter,ApiExceptionHandler,LocalHealthController,LocalAuditArchiveController}`, `persistence/{WireApprovalRepository,DynamoWireApprovalRepository,InMemoryWireApprovalRepository,TenantIsolation}`, `integrations/{StepFunctionsGateway,AwsStepFunctionsGateway,VendorDirectoryGateway,VersionedGatewaySelector,StepFunctionsArnResolver}`, `archiver/AuditStreamArchiverHandler`, `config/PlatformConfig`.
- **Infra Platform (`infra/*.tf`):** `dynamodb.tf`, `s3.tf`, `frontend_hosting.tf` (S3+CloudFront desk), `cognito.tf` (User Pool + JWT authorizer), `archiver.tf`, `api_gateway.tf` (`STATE_MACHINE_ARN_PREFIX*`), `moved.tf`.

## Backend HTTP Endpoints
- `POST /api/v1/vendors/seed` & `GET /api/v1/vendors` → `vendors.v1`
- `POST /api/v2/vendors/seed` & `GET /api/v2/vendors` → `vendors.v2`
- `POST /api/v1/transfers` → `transfers.v1` (`Idempotency-Key`, `SUBMITTER`)
- `POST /api/v2/transfers` → `transfers.v2` (policy-as-data medium tier at $20k; ASL wait 86400s)
- `GET /api/v{1,2}/transfers`, `GET …/{id}`, `POST …/gates/{gateType}/{slot}/decision`
- `GET /health` → local readiness
- `GET /api/local/audit-archive` → local Object Lock stand-in (`hashChainValid` entries)

## Step Functions Workflow
- `transfers/v1`: callback/approval waits up to 24h (`TimeoutSeconds: 86400`)
- `transfers/v2`: same graph with `TimeoutSeconds: 86400` (24h waits, matching v1)
- Workers under `features.transfers.v{1,2}.worker`

## Verification Commands
- `./scripts/verify-feature <slice>/v<N>`
- `./scripts/verify`
- `./scripts/verify-ui [--scenario happy|dual|sod|reject|all]`
- `./scripts/verify-sod-hashchain`
- `./scripts/audit-architecture [base-ref]`
- `./scripts/doctor`
