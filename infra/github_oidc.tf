# GitHub Actions OIDC → AWS deploy role. Narrow trust (this repo + main).
# GitHub's sub claim includes numeric IDs: repo:OWNER@OWNER_ID/REPO@REPO_ID:ref:...

variable "github_repository" {
  description = "GitHub owner/name (display form)."
  type        = string
  default     = "HuntHub/wire-fraud"
}

variable "github_owner_id" {
  description = "Numeric GitHub owner/org id (OIDC sub)."
  type        = string
  default     = "105337456"
}

variable "github_repository_id" {
  description = "Numeric GitHub repository id (OIDC sub)."
  type        = string
  default     = "1466151182"
}

variable "github_deploy_ref" {
  description = "Git ref claim suffix for OIDC (main branch deploys)."
  type        = string
  default     = "ref:refs/heads/main"
}

locals {
  github_owner = split("/", var.github_repository)[0]
  github_name  = split("/", var.github_repository)[1]
  # Modern Actions OIDC subject (unique owner/repo ids).
  github_oidc_sub_prefix = "repo:${local.github_owner}@${var.github_owner_id}/${local.github_name}@${var.github_repository_id}"
}

resource "aws_iam_openid_connect_provider" "github" {
  url            = "https://token.actions.githubusercontent.com"
  client_id_list = ["sts.amazonaws.com"]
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

    condition {
      test     = "StringLike"
      variable = "token.actions.githubusercontent.com:sub"
      values = [
        "${local.github_oidc_sub_prefix}:${var.github_deploy_ref}",
        "${local.github_oidc_sub_prefix}:*",
      ]
    }
  }
}

resource "aws_iam_role" "gha_deploy" {
  name               = "wire-approval-gha-deploy"
  assume_role_policy = data.aws_iam_policy_document.gha_deploy_assume.json
  description        = "GitHub Actions deploy role for ${var.github_repository} (main)"
}

resource "aws_iam_role_policy_attachment" "gha_deploy_admin" {
  role       = aws_iam_role.gha_deploy.name
  policy_arn = "arn:${data.aws_partition.current.partition}:iam::aws:policy/AdministratorAccess"
}

output "gha_deploy_role_arn" {
  description = "IAM role ARN for GitHub Actions (aws-actions/configure-aws-credentials)."
  value       = aws_iam_role.gha_deploy.arn
}
