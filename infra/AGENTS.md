# Infrastructure Rules (`infra/`)

## Root Platform Singletons vs. Versioned Feature Modules
`infra/` separates shared stateful resources from versioned compute/workflow modules:
1. **Root Platform Singletons (`infra/*.tf` — Zero-Churn Across Feature Versions):**
   - `dynamodb.tf`: Single-table `WireApprovalTable` + stream + IAM table policy.
   - `s3.tf`: Tamper-evident audit archive bucket with `Object Lock` (`GOVERNANCE`, 3-day retention).
   - `artifacts.tf`: Private versioned bucket for immutable shaded JAR releases (`releases/<sha>/…` + `metadata/current.json`).
   - `archiver.tf`: Platform DynamoDB Stream -> S3 archiver Lambda (`com.wireapproval.platform.archiver.AuditStreamArchiverHandler`).
   - `api_gateway.tf`: HTTP API Gateway + shared Spring proxy Lambda (`com.wireapproval.platform.runtime.StreamLambdaHandler`) scoped via `STATE_MACHINE_ARN_PREFIX` (`WireApprovalStateMachine*`) so adding `v2..vN` never edits `api_gateway.tf`.
   - `moved.tf`: Preserves existing Terraform state addresses across module refactors without recreating AWS resources.
2. **Thin Composition Manifest (`infra/main.tf`) & Versioned Feature Modules (`infra/modules/<slice>/v<N>/`):**
   - `infra/modules/transfers/v2`: Worker Lambdas (`score`, `gate`, `finalize`, `rejection`, `quarantine` with `live` SnapStart aliases), `WireApprovalStateMachine` (`asl.tftpl`), and `/api/v2/transfers*` API Gateway routes.
   - `infra/modules/vendors/v2`: `/api/v2/vendors*` API Gateway routes.

## Deployment & Versioning Safety
- **Release authority:** GitHub Actions `Deploy` on `main` (OIDC role `wire-approval-gha-deploy`). Local ship is break-glass only. Remote state: S3 + DynamoDB lock (`./scripts/bootstrap-tf-backend`).
- **Protected Stateful Resources:** Never apply a plan that destroys or replaces `aws_dynamodb_table.wire`, `module.transfers_v*.aws_sfn_state_machine.wire`, or `aws_s3_bucket.audit`. Stop and ask the user first.
- **In-Flight Workflow Isolation:** Step Functions `waitForTaskToken` states pause up to 24 hours (`TimeoutSeconds: 86400`). Breaking workflow changes must instantiate `module "transfers_v<N+1>"` (`version_tag = "v<N+1>"`, `name_suffix = "-v<N+1>"`) in `infra/main.tf` alongside `transfers_v<N>` until `transfers_v<N>` has `0` `RUNNING` executions.
- **Immutable JAR releases:** Backend bytes live at `s3://$artifacts_bucket/releases/<git-sha>/wire-approval-engine.jar`. Terraform pins `jar_release` + `jar_base64sha256` via gitignored `release.auto.tfvars` (from `./scripts/ship-backend` or `./scripts/pull-jar-release`). Lambdas use `s3_bucket` / `s3_key` / `source_code_hash` — not local `filename`.
- **Atomic shaded JAR:** One release pin feeds `aws_lambda_function.api`, `aws_lambda_function.archiver`, and all `module.transfers_v2` workers. Never `-target` a subset. Backend ship = `./scripts/ship-backend` (`ALLOW_JAR_PUBLISH=1`).
- **Infra-only applies:** Do **not** re-package. Pull the pin if needed, then plan/apply; unchanged pin ⇒ no Lambda code updates. `./scripts/assert-tf-plan` fails closed on surprise jar churn.
- **Google SSO credentials:** Live in SSM (`./scripts/seed-google-sso-ssm`). Empty `TF_VAR_google_oauth_*` must not destroy the Cognito Google IdP.
- **Plan gate:** `./scripts/assert-tf-plan <plan.tfplan>` after every `terraform plan -out=...` and before `terraform apply`.

