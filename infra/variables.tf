variable "jar_release" {
  description = "Immutable backend release id (usually git sha). Written by ./scripts/ship-backend into release.auto.tfvars."
  type        = string
}

variable "jar_base64sha256" {
  description = "base64-encoded SHA-256 of the shaded JAR for this jar_release (Lambda source_code_hash)."
  type        = string
}

locals {
  jar_s3_bucket = aws_s3_bucket.artifacts.id
  jar_s3_key    = "releases/${var.jar_release}/wire-approval-engine.jar"
  jar_hash      = var.jar_base64sha256
}
