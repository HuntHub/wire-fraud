# Feature & Architecture Map

## Versioned Feature Slice Matrix

| Slice | Active Version | Frontend (`frontend/src/features/`) | Backend (`com.wireapproval.features.`) | Infrastructure (`infra/modules/`) | Flag (`?flags=`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Submit Wire** | `v1` | `submit/v1/` (`SubmitWireV1`) | Uses `transfers.v1` + `vendors.v1` | Uses `transfers/v1` + `vendors/v1` | `submit_v2` (reserved) |
| **Transfer Queue** | `v1` | `queue/v1/` (`QueueV1`) | Uses `transfers.v1` | Uses `transfers/v1` | `queue_v2` (reserved) |
| **Wire Dossier** | `v1` | `dossier/v1/` (`DossierV1`) | Uses `transfers.v1` | Uses `transfers/v1` | `dossier_v2` (reserved) |
| **Transfers Engine** | `v1` | Consumed via `/api/v1/transfers*` | `transfers/v1/` (+ `worker/*`) | `infra/modules/transfers/v1/` | `STATE_MACHINE_ARN_V1` |
| **Vendor Directory** | `v1` | Consumed via `/api/v1/vendors*` | `vendors/v1/` (implements `VendorDirectoryGateway`) | `infra/modules/vendors/v1/` | `/api/v1/vendors*` |

## Shared & Platform Foundations
- **Frontend Shared (`frontend/src/shared/`):** `domain/types.ts`, `domain/eligibility.ts`, `ui/{StatusStamp,FormField,DetailItem}.tsx`.
- **Frontend Platform (`frontend/src/platform/`):** `api/httpClient.ts`, `auth/PersonaContext.tsx`, `rbac/RequireRole.tsx`, `flags/FlagContext.tsx`, `shell/{DeskShell,FeatureSlot,App}.tsx`.
- **Backend Shared (`com.wireapproval.shared`):** `domain/*` records/enums, `crypto/{AccountFingerprint,HashChainService,Timestamps}`, `error/*`.
- **Backend Platform (`com.wireapproval.platform`):** `runtime/{WireApprovalApplication,StreamLambdaHandler}`, `identity/RequestIdentityResolver`, `web/{ApiExceptionHandler,LocalHealthController}`, `persistence/{WireApprovalRepository,DynamoWireApprovalRepository,InMemoryWireApprovalRepository}`, `integrations/{StepFunctionsGateway,AwsStepFunctionsGateway,VendorDirectoryGateway}`, `archiver/AuditStreamArchiverHandler`, `config/PlatformConfig`.
- **Infra Platform (`infra/*.tf`):** `dynamodb.tf` (`WireApprovalTable`), `s3.tf` (audit bucket with Object Lock), `archiver.tf` (stream archiver Lambda), `api_gateway.tf` (HTTP API + shared API Lambda), `moved.tf`.

## Backend HTTP Endpoints
- `POST /api/v1/vendors/seed` & `GET /api/v1/vendors` -> `features.vendors.v1.VendorController`
- `POST /api/v1/transfers` -> `features.transfers.v1.TransferController.create` (`Idempotency-Key` required, `Role.SUBMITTER` only)
- `GET /api/v1/transfers` -> `features.transfers.v1.TransferController.list` (omits audit events and `taskToken`)
- `GET /api/v1/transfers/{id}` -> `features.transfers.v1.TransferController.get` (chronological events + `hashChainValid`, never `taskToken`)
- `POST /api/v1/transfers/{id}/gates/{gateType}/{slot}/decision` -> `features.transfers.v1.TransferController.decide` (`APPROVE` | `REJECT`, enforces `SegregationOfDuties`)
- `GET /health` -> `platform.web.LocalHealthController` (`@Profile("local")` readiness probe)

## Step Functions Workflow (`infra/modules/transfers/v1/asl.tftpl` & `features.transfers.v1.worker`)
- `ValidateAndScoreRisk` -> `ValidateAndScoreRiskHandler` (`SINGLE` < 25, `DUAL_SEQUENTIAL` 25–49, `DUAL_PARALLEL` ≥ 50 or callback required)
- `WaitForCallbackVerification` -> `CreateGateTokenHandler` (`CALLBACK / PRIMARY`, `CALLBACK_OFFICER`)
- `SingleApproverGate` / `SequentialApproverStep1..2` / `ParallelDualApproval` -> `CreateGateTokenHandler` (`APPROVAL / SLOT_1..2`)
- `FinalizeAndRelease` -> `FinalizeReleaseHandler` (`APPROVED_FOR_RELEASE`)
- `HandleRejectionOrTimeout` -> `HandleRejectionOrTimeoutHandler` (`REJECTED` / `EXPIRED`, voids sibling pending gates)
- `QuarantineTransfer` -> `QuarantineHandler` (`QUARANTINED` on unexpected worker failure)

## Verification Commands
- `./scripts/verify-feature <slice>/v<N>`: Fast slice-scoped verification across matching `frontend`, `backend`, and `infra` slices plus cross-version isolation checks.
- `./scripts/verify`: Full TypeScript, ESLint, `dependency-cruiser`, Maven unit + ArchUnit + `jqwik` property + `@Profile("local")` integration tests, and Terraform `fmt`/`validate`.
- `./scripts/verify-ui`: Boots `@Profile("local")` backend + Vite frontend and runs headless Playwright end-to-end verification (saving screenshots and logs to `.artifacts/`).
