variable "aws_region" {
  type    = string
  default = "us-east-1"
}

variable "project" {
  type    = string
  default = "support-copilot"
}

variable "vpc_cidr" {
  type    = string
  default = "10.40.0.0/16"
}

variable "db_username" {
  type    = string
  default = "copilot"
}

variable "db_password" {
  type      = string
  sensitive = true
  default   = "change-me-in-tfvars"
}

variable "container_image" {
  type    = string
  default = "public.ecr.aws/example/support-copilot:latest"
}

variable "enable_msk" {
  type        = bool
  default     = false
  description = "MSK is optional. Ingestion can fall back to an in-process queue for small cloud footprints; enable MSK when Kafka is required."
}

variable "enable_bedrock" {
  type        = bool
  default     = false
  description = "When true, the task role can invoke Bedrock models as an optional chat/embedding provider."
}

variable "desired_count" {
  type    = number
  default = 2
}
