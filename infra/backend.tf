# Remote state — required for CI as the release authority (not laptop-local state).
# Bootstrap once: ./scripts/bootstrap-tf-backend
terraform {
  backend "s3" {
    bucket         = "wire-approval-tfstate-471112682820"
    key            = "wire-approval/terraform.tfstate"
    region         = "us-east-1"
    dynamodb_table = "wire-approval-terraform-locks"
    encrypt        = true
  }
}
