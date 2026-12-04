---
name: deploy-wire-approval
description: Builds the wire-approval Java 21 backend JAR and deploys it with Terraform from infra/. Use when the user asks to deploy, apply, plan, ship, or publish this app, the backend, the Lambdas, or the Terraform stack.
---

# Deploy wire approval

Terraform in `infra/` is the only deploy path. It publishes one shaded JAR to the API Lambda and the worker Lambdas, plus Cognito + S3/CloudFront for the desk. After apply, publish the SPA with `.cursor/skills/deploy-wire-approval/scripts/deploy-frontend.sh` (sets `VITE_API_BASE_URL` and Cognito env from Terraform outputs).

Run AWS and Terraform with unrestricted permissions. Use the default credentials in `~/.aws`. Region is `us-east-1` unless the environment overrides it.

## When to apply

- Plan, preview, or "what would change": package, then `terraform plan`. Stop.
- Deploy, apply, or ship: package, plan, then `terraform apply`.
- `terraform destroy` only when the user explicitly asks. Audit objects use governance retention for 3 days, so deleting the bucket can fail until that window ends.

If the plan destroys or replaces the DynamoDB table, the state machine, or the audit bucket, stop and report that before applying.

## Package

From the repo root:

```bash
.cursor/skills/deploy-wire-approval/scripts/package-backend.sh
```

The script points `JAVA_HOME` at Homebrew `openjdk@21` and runs `mvn clean package` in `backend/`. Stop if tests or the build fail. The JAR must be `backend/target/wire-approval-engine.jar`. Terraform hashes that path (`jar_path`) and publishes a new Lambda version. The `live` aliases follow that version. API Gateway and Step Functions invoke the alias, not `$LATEST`.

## Plan and apply

```bash
cd infra
terraform init -input=false
aws sts get-caller-identity
terraform plan -input=false -out=/tmp/wire-approval.tfplan
```

Tell the user the account, user ARN, region, and the add / change / destroy counts before applying.

Apply only for an explicit deploy request, and only when the plan does not destroy the table, state machine, or audit bucket:

```bash
terraform apply -input=false /tmp/wire-approval.tfplan
```

### Background applies (default)

Always run `terraform plan` (when paired with apply), `terraform apply`, and `deploy-frontend.sh` as **background shells** (`block_until_ms: 0`) so a queued user message cannot cancel SnapStart/Lambda publishes mid-flight. Watch for `Apply complete!`, `Error:`, and a final `DEPLOY_DONE` marker; smoke-check the terminal once after start, then leave the chat free. Do **not** run two applies against the same `infra/` state in parallel (Terraform state lock). Package can stay foreground if it finishes quickly; if packaging is slow, background that too and chain apply after it succeeds.

Do not commit `.terraform/`, `*.tfstate`, or plan files. Commit `.terraform.lock.hcl` only when the user asks to commit Terraform changes.

## Report

After apply, print `api_url`, `desk_url`, `cognito_hosted_ui_domain`, `cognito_client_id`, `cognito_operator_username`, `table_name`, `audit_bucket_name`, and `state_machine_arn`. Then run:

```bash
.cursor/skills/deploy-wire-approval/scripts/deploy-frontend.sh
```

First Cognito login uses `desk_operator_temporary_password` (default in `infra/variables` / `cognito.tf`); Hosted UI forces a password change.
