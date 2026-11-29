variable "jar_path" {
  description = "Path to the shaded backend JAR, relative to this directory or absolute."
  type        = string
  default     = "../backend/target/wire-approval-engine.jar"
}
