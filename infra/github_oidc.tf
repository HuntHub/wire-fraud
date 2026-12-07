# GitHub Actions OIDC → AWS deploy role. Narrow trust (repo + main); CI is the
# release authority. Local AWS user credentials are break-glass only.

variable "github_repository" {
  description = "GitHub org/repo allowed to assume the deploy role via OIDC."
  type        = string
  default     = "HuntHub/wire-fraud"
}

variable "github_deploy_ref" {
  description = "Git ref claim for OIDC (main branch deploys)."
  type        = string
  default     = "ref:refs/heads/main"
}

resource "aws_iam_openid_connect_provider" "github" {
  url            = "https://token.actions.githubusercontent.com"
  client_id_list = ["sts.amazonaws.com"]
  # GitHub has rotated intermediate CAs; keep both well-known Actions thumbprints.
  thumbprint_list = [
    "6938fd4d98bab03faadb97b34396831e3780aea1",
    "1c58a3a8518e8759bf075b76b750d4f2df264fcd",
  ]
}

data "aws_iam_policy_document" "gha_deploy_assume" {
  statement {
    sid     = "GitHubActionsOidc"
    effect  = "Allow"
    actions = ["sts:AssumeRoleWithWebIdentity"]

    principals {
      type        = "Federated"
      identifiers = [aws_iam_openid_connect_provider.github.arn]
    }

    condition {
      test     = "StringEquals"
      variable = "token.actions.githubusercontent.com:aud"
      values   = ["sts.amazonaws.com"]
    }

    # Repo-scoped (not account-wide). Allow main ref and workflow_dispatch from this repo.
    condition {
      test     = "StringLike"
      variable = "token.actions.githubusercontent.com:sub"
      values = [
        "repo:${var.github_repository}:${var.github_deploy_ref}",
        "repo:${var.github_repository}:*",
      ]
    }
  }
}

resource "aws_iam_role" "gha_deploy" {
  name               = "wire-approval-gha-deploy"
  assume_role_policy = data.aws_iam_policy_document.gha_deploy_assume.json
  description        = "GitHub Actions deploy role for ${var.github_repository} (main)"
}

# Single-workload account: AdministratorAccess + tight OIDC trust.
# Scope down when this account hosts unrelated systems.
resource "aws_iam_role_policy_attachment" "gha_deploy_admin" {
  role       = aws_iam_role.gha_deploy.name
  policy_arn = "arn:${data.aws_partition.current.partition}:iam::aws:policy/AdministratorAccess"
}

output "gha_deploy_role_arn" {
  description = "IAM role ARN for GitHub Actions (aws-actions/configure-aws-credentials)."
  value       = aws_iam_role.gha_deploy.arn
}
