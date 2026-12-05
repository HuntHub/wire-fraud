#!/usr/bin/env bash
# Build the Vite desk and sync to the Terraform-managed S3 + CloudFront distribution.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../../../.." && pwd)"
cd "$ROOT"

if ! command -v terraform >/dev/null; then
  echo "terraform is required" >&2
  exit 1
fi
if ! command -v aws >/dev/null; then
  echo "aws CLI is required" >&2
  exit 1
fi

API_URL="$(terraform -chdir=infra output -raw api_url)"
DESK_BUCKET="$(terraform -chdir=infra output -raw desk_bucket_name)"
DIST_ID="$(terraform -chdir=infra output -raw desk_distribution_id)"
COGNITO_DOMAIN="$(terraform -chdir=infra output -raw cognito_hosted_ui_domain)"
COGNITO_CLIENT="$(terraform -chdir=infra output -raw cognito_client_id)"
DESK_URL="$(terraform -chdir=infra output -raw desk_url)"

GOOGLE_SSO_ENABLED="$(terraform -chdir=infra output -raw google_sso_enabled 2>/dev/null || echo false)"

export VITE_API_BASE_URL="$API_URL"
export VITE_COGNITO_DOMAIN="$COGNITO_DOMAIN"
export VITE_COGNITO_CLIENT_ID="$COGNITO_CLIENT"
export VITE_COGNITO_REDIRECT_URI="${DESK_URL}/"
export VITE_GOOGLE_SSO="$GOOGLE_SSO_ENABLED"

npm --prefix frontend ci
npm --prefix frontend run build

aws s3 sync frontend/dist "s3://${DESK_BUCKET}/" --delete
aws cloudfront create-invalidation --distribution-id "$DIST_ID" --paths "/*" >/dev/null

echo "Desk published: ${DESK_URL}"
echo "Cognito users: $(terraform -chdir=infra output -json cognito_persona_usernames 2>/dev/null || true) + $(terraform -chdir=infra output -raw cognito_operator_username)"
echo "Sign in via Hosted UI as alice/carol/… — actor comes from the token (no persona spoofing)."
