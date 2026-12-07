---
name: deploy-wire-approval
description: Builds the wire-approval Java 21 backend JAR and deploys it with Terraform from infra/. Use when the user asks to deploy, apply, plan, ship, or publish this app, the backend, the Lambdas, or the Terraform stack.
---

# Deploy wire approval

## Production path (source of truth)

**GitHub Actions `Deploy` workflow** (`.github/workflows/deploy.yml`) on `main`:

1. OIDC → IAM role `wire-approval-gha-deploy` (no long-lived access keys)
2. `./scripts/verify`
3. `./scripts/ship-backend` — package → S3 `releases/<git-sha>/` → pin → Terraform apply (all jar Lambdas)
4. `deploy-frontend.sh` — CloudFront desk

Remote Terraform state: S3 `wire-approval-tfstate-<account>` + DynamoDB lock `wire-approval-terraform-locks` (`./scripts/bootstrap-tf-backend` once).

Interview / ops framing: **CI is the release authority**; the laptop is not.

## Break-glass (local)

Same scripts CI runs — only when main/OIDC is unavailable or for emergency hotfix. Requires AWS creds that can assume the same blast radius, remote state initialized, and `infra/release.auto.tfvars` (from prior ship or `./scripts/pull-jar-release`).

```bash
./scripts/ship-backend              # backend
./scripts/pull-jar-release          # infra-only pin sync
cd infra && terraform plan/apply    # infra-only (unchanged pin ⇒ no Lambda code churn)
.cursor/skills/deploy-wire-approval/scripts/deploy-frontend.sh
```

Never `-target` a subset of jar-backed Lambdas. Never deploy from a local-only Terraform state.

## Google SSO

SSM via `./scripts/seed-google-sso-ssm`. Empty `TF_VAR_google_oauth_*` must not destroy the IdP.

## Plan gate

Every apply path runs `./scripts/assert-tf-plan` (ship-backend sets `ALLOW_JAR_PUBLISH=1`).

## Background applies (agents)

Long `terraform apply` / ship / frontend publish: background shells (`block_until_ms: 0`). Do not parallel-apply the same state.
