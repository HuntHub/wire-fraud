variable "version_tag" {
  type = string
}

variable "name_suffix" {
  type    = string
  default = ""
}

variable "partition" {
  type = string
}

variable "jar_s3_bucket" {
  type = string
}

variable "jar_s3_key" {
  type = string
}

variable "jar_hash" {
  type = string
}

variable "table_name" {
  type = string
}

variable "table_policy_arn" {
  type = string
}

variable "lambda_assume_json" {
  type = string
}

variable "api_id" {
  type = string
}

variable "api_integration_id" {
  type = string
}

variable "authorization_type" {
  type    = string
  default = "NONE"
}

variable "authorizer_id" {
  type    = string
  default = null
}
