variable "jar_path" {
  description = "Path to the shaded backend JAR, relative to this directory or absolute."
  type        = string
  default     = "../backend/target/wire-approval-engine.jar"
}

locals {
  jar_file = abspath("${path.module}/${var.jar_path}")
  jar_hash = filebase64sha256(local.jar_file)
}
