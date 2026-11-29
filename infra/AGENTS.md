# Infrastructure Rules (`infra/`)

## Root Platform Singletons vs. Versioned Feature Modules
`infra/` separates shared stateful resources from versioned compute/workflow modules:
1. **Root Platform Singletons (`infra/*.tf`):**
   - `dynamodb.tf`: Single-table `WireApprovalTable` + stream + IAM table policy.
   - `s3.tf`: Tamper-evident audit archive bucket with `Object Lock` (`GOVERNANCE`, 3-day retention).
   - `archiver.tf`: Platform DynamoDB Stream -> S3 archiver Lambda (`com.wireapproval.platform.archiver.AuditStreamArchiverHandler`).
   - `api_gateway.tf`: HTTP API Gateway + shared Spring proxy Lambda (`com.wireapproval.platform.runtime.StreamLambdaHandler`) wired with `STATE_MACHINE_ARN_V<N>` env vars.
   - `moved.tf`: Preserves existing Terraform state addresses across module refactors without recreating AWS resources.
2. **Versioned Feature Modules (`infra/modules/<slice>/v<N>/`):**
   - `infra/modules/transfers/v1`: Worker Lambdas (`score`, `gate`, `finalize`, `rejection`, `quarantine` with `live` SnapStart aliases), `WireApprovalStateMachine` (`asl.tftpl`), and `/api/v1/transfers*` API Gateway routes.
   - `infra/modules/vendors/v1`: `/api/v1/vendors*` API Gateway routes.

## Deployment & Versioning Safety
- **Protected Stateful Resources:** Never apply a plan that destroys or replaces `aws_dynamodb_table.wire`, `module.transfers_v1.aws_sfn_state_machine.wire`, or `aws_s3_bucket.audit`. Stop and ask the user first.
- **In-Flight Workflow Isolation:** Step Functions `waitForTaskToken` states pause up to 24 hours (`TimeoutSeconds: 86400`). Breaking workflow changes must instantiate `module "transfers_v2"` (`source = "./modules/transfers/v2"`, `version_tag = "v2"`, `name_suffix = "-v2"`) alongside `transfers_v1` until `transfers_v1` has `0` `RUNNING` executions.
- **Packaging Prerequisite:** Always rebuild `backend/target/wire-approval-engine.jar` via `.cursor/skills/deploy-wire-approval/scripts/package-backend.sh` before `terraform plan` or `terraform apply`.
