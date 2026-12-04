# Builds the images for the end-to-end tests and keeps their layers between runs,
# so Maven only downloads dependencies again when a pom.xml changes.

variable "SAVE_CACHE" {
  default = "false"
}

group "default" {
  targets = ["service"]
}

target "service" {
  name = service
  matrix = {
    service = ["analytics-service", "api-gateway", "appointment-service", "auth-service", "billing-service", "patient-service"]
  }
  context    = service
  tags       = ["patient-management-${service}"]
  cache-from = ["type=gha,scope=${service}"]
  cache-to   = SAVE_CACHE == "true" ? ["type=gha,scope=${service},mode=max"] : []
}
