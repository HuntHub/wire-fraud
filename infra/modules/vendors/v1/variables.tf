variable "version_tag" {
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
